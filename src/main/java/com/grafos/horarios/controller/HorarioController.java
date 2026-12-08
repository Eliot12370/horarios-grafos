package com.grafos.horarios.controller;

import com.grafos.horarios.algorithm.ForwardCheckingSolver;
import com.grafos.horarios.entity.*;
import com.grafos.horarios.model.*;
import com.grafos.horarios.repository.CursoRepository;
import com.grafos.horarios.service.ExcelImportService;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/horarios")
public class HorarioController {

    private final CursoRepository cursoRepo;
    private final ExcelImportService excelImportService;
    private final ForwardCheckingSolver solver = new ForwardCheckingSolver();

    public HorarioController(CursoRepository cursoRepo, ExcelImportService excelImportService) {
        this.cursoRepo = cursoRepo;
        this.excelImportService = excelImportService;
    }

    @GetMapping("/catalogo")
    public List<CursoEntity> obtenerCatalogo() {
        return cursoRepo.findAll();
    }

    @PostMapping("/cursos")
    public ResponseEntity<?> crearCurso(@RequestBody NuevoCursoDTO dto) {
        if (cursoRepo.existsByCodigo(dto.codigo.trim().toUpperCase())) {
            return ResponseEntity.badRequest().body(Map.of("error", "Ya existe un curso con ese código."));
        }
        String cicloLimpio = (dto.ciclo == null || dto.ciclo.isBlank()) ? "General" : dto.ciclo.trim();
        CursoEntity curso = new CursoEntity(cicloLimpio, dto.codigo.trim().toUpperCase(), dto.nombre.trim(), dto.creditos);

        for (NuevaSeccionDTO sDto : dto.secciones) {
            SeccionEntity seccion = new SeccionEntity(sDto.codigoSeccion.trim(), sDto.profesor.trim(), curso);
            for (BloqueDTO bDto : sDto.bloques) {
                // Convierte minutos enviados por el modal web a índice de hora [0, 14] (0 = 08:00, 14 = 22:00)
                int iniH = (bDto.inicioMinutos / 60) - BloqueHorario.HORA_BASE;
                int finH = (bDto.finMinutos / 60) - BloqueHorario.HORA_BASE;
                if (iniH < 0 || finH > BloqueHorario.HORA_MAX || iniH >= finH) {
                    return ResponseEntity.badRequest().body(
                            Map.of("error", "El horario debe estar dentro del rango permitido (08:00 a 22:00).")
                    );
                }
                seccion.getBloques().add(new BloqueEntity(bDto.dia, iniH, finH, seccion));
            }
            curso.getSecciones().add(seccion);
        }
        return ResponseEntity.ok(cursoRepo.save(curso));
    }

    @PostMapping("/importar-excel")
    public ResponseEntity<?> importarExcel(@RequestParam("file") MultipartFile file) {
        try {
            if (file.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("error", "El archivo Excel está vacío."));
            }
            int cursosImportados = excelImportService.importarDesdeExcel(file);
            return ResponseEntity.ok(Map.of(
                    "mensaje", "Oferta académica cargada correctamente.",
                    "cursosImportados", cursosImportados,
                    "catalogo", cursoRepo.findAll()
            ));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", "Error al leer el archivo Excel: " + e.getMessage()));
        }
    }

    @GetMapping("/plantilla-excel")
    public ResponseEntity<byte[]> descargarPlantillaExcel() throws Exception {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Horarios");
            String[] cols = {"Ciclo", "Codigo", "Curso", "Creditos", "Seccion", "Profesor", "Dia", "Hora_Inicio", "Hora_Fin"};
            Row header = sheet.createRow(0);
            for (int i = 0; i < cols.length; i++) {
                header.createCell(i).setCellValue(cols[i]);
            }
            String[][] ejemplos = {
                    {"Ciclo V", "MAT301", "Matemática Discreta II", "4", "A", "Dr. Leonhard Euler", "Lunes", "08:00", "10:00"},
                    {"Ciclo V", "MAT301", "Matemática Discreta II", "4", "A", "Dr. Leonhard Euler", "Miércoles", "08:00", "10:00"},
                    {"Ciclo VI", "IA401", "Inteligencia Artificial", "4", "01", "Dr. Alan Turing", "Martes", "10:00", "12:00"}
            };
            for (int r = 0; r < ejemplos.length; r++) {
                Row row = sheet.createRow(r + 1);
                for (int c = 0; c < ejemplos[r].length; c++) {
                    row.createCell(c).setCellValue(ejemplos[r][c]);
                }
            }
            wb.write(out);
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=plantilla_horarios.xlsx")
                    .contentType(MediaType.APPLICATION_OCTET_STREAM)
                    .body(out.toByteArray());
        }
    }

    @PostMapping("/optimizar")
    public ResponseEntity<?> optimizar(@RequestBody SolicitudOptimizacionDTO req) {
        if (req.cursos == null || req.cursos.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Debe seleccionar al menos un curso."));
        }

        GrafoNPartito grafo = new GrafoNPartito();
        int nodoId = 0;

        for (CursoSeleccionadoDTO cDto : req.cursos) {
            Optional<CursoEntity> optCurso = cursoRepo.findById(cDto.cursoId);
            if (optCurso.isEmpty()) continue;
            CursoEntity curso = optCurso.get();

            List<Long> idsOrdenados = cDto.seccionesIdsOrdenadas;
            int totalVi = idsOrdenados.size();
            if (totalVi == 0) continue;

            Map<Long, SeccionEntity> mapaSec = curso.getSecciones().stream()
                    .collect(Collectors.toMap(SeccionEntity::getId, s -> s));

            List<Seccion> particion = new ArrayList<>();
            for (int idx = 0; idx < totalVi; idx++) {
                SeccionEntity sEnt = mapaSec.get(idsOrdenados.get(idx));
                if (sEnt == null) continue;

                List<BloqueHorario> bloques = sEnt.getBloques().stream()
                        .map(b -> new BloqueHorario(b.getDia(), b.getInicioHora(), b.getFinHora()))
                        .toList();

                particion.add(new Seccion(
                        nodoId++,
                        curso.getCodigo(),
                        curso.getNombre(),
                        curso.getCreditos(),
                        cDto.esPrioritario,
                        sEnt.getCodigoSeccion(),
                        sEnt.getProfesor(),
                        idx + 1,
                        totalVi,
                        bloques
                ));
            }
            if (!particion.isEmpty()) {
                grafo.agregarParticion(particion);
            }
        }

        grafo.construirAristasCompatibilidad();
        ForwardCheckingSolver.ResultadoOptimizacion res = solver.resolver(grafo, req.creditosMaximos, req.topK);

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("resultado", res);
        respuesta.put("grafo", Map.of(
                "particiones", grafo.getParticiones(),
                "aristas", grafo.obtenerListaAristas()
        ));
        return ResponseEntity.ok(respuesta);
    }

    public static class SolicitudOptimizacionDTO {
        public int creditosMaximos;
        public int topK;
        public List<CursoSeleccionadoDTO> cursos;
    }

    public static class CursoSeleccionadoDTO {
        public Long cursoId;
        public boolean esPrioritario;
        public List<Long> seccionesIdsOrdenadas;
    }

    public static class NuevoCursoDTO {
        public String ciclo;
        public String codigo;
        public String nombre;
        public int creditos;
        public List<NuevaSeccionDTO> secciones;
    }

    public static class NuevaSeccionDTO {
        public String codigoSeccion;
        public String profesor;
        public List<BloqueDTO> bloques;
    }

    public static class BloqueDTO {
        public int dia;
        public int inicioMinutos;
        public int finMinutos;
    }
}