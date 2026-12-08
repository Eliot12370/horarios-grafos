let catalogoCursos = [];
// Map<cursoId, { curso, seccionesIdsOrdenadas, esPrioritario }>
const seleccionUsuario = new Map();
let ultimaRespuesta = null;
let cursoIdModalActual = null;

const PALETA_COLORES = ["#2563eb", "#059669", "#7c3aed", "#db2777", "#d97706", "#0891b2", "#4f46e5"];
const DIAS_SEMANA = ["", "Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo"];

document.addEventListener("DOMContentLoaded", async () => {
    dibujarGrillaBase();

    document.getElementById("btnOptimizar").addEventListener("click", ejecutarOptimizacion);
    document.getElementById("creditosMax").addEventListener("input", actualizarCreditosUI);

    document.getElementById("inputExcel").addEventListener("change", subirArchivoExcel);
    document.getElementById("selectCiclo").addEventListener("change", renderizarListaCursosCompacta);
    document.getElementById("buscadorCursos").addEventListener("input", renderizarListaCursosCompacta);

    document.getElementById("tabVistaHorario").addEventListener("click", () => cambiarVista("horario"));
    document.getElementById("tabVistaGrafo").addEventListener("click", () => cambiarVista("grafo"));

    document.getElementById("btnCerrarModalSecciones").addEventListener("click", cerrarModalSecciones);
    document.getElementById("btnConfirmarSecciones").addEventListener("click", cerrarModalSecciones);

    document.getElementById("btnAbrirModalBD").addEventListener("click", () => document.getElementById("modalBD").classList.remove("hidden"));
    document.getElementById("btnCerrarModal").addEventListener("click", () => document.getElementById("modalBD").classList.add("hidden"));
    document.getElementById("btnBdAddBloque").addEventListener("click", agregarBloqueModalBD);
    document.getElementById("btnBdAddSeccion").addEventListener("click", agregarSeccionModalBD);
    document.getElementById("btnGuardarEnBD").addEventListener("click", guardarCursoEnBD);

    try {
        await cargarCatalogoDesdeBD();
    } catch (err) {
        console.error("Error cargando catálogo inicial:", err);
    }
});

async function cargarCatalogoDesdeBD() {
    const res = await fetch("/api/horarios/catalogo");
    catalogoCursos = await res.json();
    poblarSelectorCiclos();
    renderizarListaCursosCompacta();
    renderizarSeleccionados();
    actualizarCreditosUI();
}

function poblarSelectorCiclos() {
    const select = document.getElementById("selectCiclo");
    const ciclos = [...new Set(catalogoCursos.map(c => c.ciclo || "General"))].sort();
    select.innerHTML = `<option value="">-- Elegir Ciclo --</option>` +
        ciclos.map(c => `<option value="${c}">${c}</option>`).join("");
    if (ciclos.length > 0) {
        select.value = ciclos[0];
    }
}

async function subirArchivoExcel(e) {
    const file = e.target.files[0];
    if (!file) return;

    const formData = new FormData();
    formData.append("file", file);

    try {
        const res = await fetch("/api/horarios/importar-excel", { method: "POST", body: formData });
        const data = await res.json();
        if (!res.ok) {
            alert(data.error || "Error al importar el archivo Excel.");
            return;
        }
        seleccionUsuario.clear();
        catalogoCursos = data.catalogo;
        poblarSelectorCiclos();
        renderizarListaCursosCompacta();
        renderizarSeleccionados();
        actualizarCreditosUI();
        alert(`Se cargaron ${data.cursosImportados} cursos desde "${file.name}".`);
    } catch (err) {
        alert("No se pudo conectar con el servidor al subir el Excel.");
    } finally {
        e.target.value = "";
    }
}

function renderizarListaCursosCompacta() {
    const cont = document.getElementById("listaCursosCompacta");
    const cicloElegido = document.getElementById("selectCiclo").value;
    const textoBuscado = document.getElementById("buscadorCursos").value.trim().toLowerCase();

    if (!cicloElegido && !textoBuscado) {
        cont.innerHTML = `<p class="empty-msg">Selecciona un ciclo arriba o escribe en el buscador para añadir cursos.</p>`;
        return;
    }

    const filtrados = catalogoCursos.filter(c => {
        if (textoBuscado) {
            return c.nombre.toLowerCase().includes(textoBuscado) ||
                c.codigo.toLowerCase().includes(textoBuscado) ||
                (c.ciclo && c.ciclo.toLowerCase().includes(textoBuscado));
        }
        return (c.ciclo || "General") === cicloElegido;
    });

    if (filtrados.length === 0) {
        cont.innerHTML = `<p class="empty-msg">No se encontraron cursos con ese filtro.</p>`;
        return;
    }

    cont.innerHTML = "";
    filtrados.forEach(curso => {
        const yaAgregado = seleccionUsuario.has(curso.id);
        const row = document.createElement("div");
        row.className = "curso-row";
        row.innerHTML = `
            <div>
                <div class="curso-row-title">${curso.codigo} - ${curso.nombre}</div>
                <div class="curso-row-sub">
                    <span class="badge-ciclo-mini">${curso.ciclo || "General"}</span> · ${curso.creditos} créd. · ${curso.secciones.length} secciones
                </div>
            </div>
            <button type="button" class="btn-add-curso ${yaAgregado ? "added" : ""}" ${yaAgregado ? "disabled" : ""}>
                ${yaAgregado ? "✓ Añadido" : "+ Añadir"}
            </button>
        `;
        if (!yaAgregado) {
            row.querySelector("button").addEventListener("click", () => agregarCursoASeleccion(curso));
        }
        cont.appendChild(row);
    });
}

function agregarCursoASeleccion(curso) {
    seleccionUsuario.set(curso.id, {
        curso: curso,
        seccionesIdsOrdenadas: curso.secciones.map(s => s.id),
        esPrioritario: false
    });
    renderizarSeleccionados();
    renderizarListaCursosCompacta();
    actualizarCreditosUI();
}

function quitarCursoDeSeleccion(cursoId) {
    seleccionUsuario.delete(cursoId);
    renderizarSeleccionados();
    renderizarListaCursosCompacta();
    actualizarCreditosUI();
}

function togglePrioridadCurso(cursoId) {
    const item = seleccionUsuario.get(cursoId);
    if (!item) return;
    item.esPrioritario = !item.esPrioritario;
    renderizarSeleccionados();
}

function renderizarSeleccionados() {
    const cont = document.getElementById("listaCursosSeleccionados");
    if (seleccionUsuario.size === 0) {
        cont.innerHTML = `<p class="empty-msg">Aún no has seleccionado cursos.</p>`;
        return;
    }

    cont.innerHTML = "";
    seleccionUsuario.forEach((item, cursoId) => {
        const c = item.curso;
        const div = document.createElement("div");
        div.className = `sel-item ${item.esPrioritario ? "prioritario" : ""}`;
        div.innerHTML = `
            <div class="sel-item-top">
                <div class="sel-item-info">
                    <strong>${c.codigo} - ${c.nombre}</strong>
                    <small>${c.ciclo || "General"} · ${c.creditos} créd. · ${item.seccionesIdsOrdenadas.length}/${c.secciones.length} sec. activas</small>
                </div>
            </div>
            <div class="sel-item-actions">
                <button type="button" class="btn-prio-toggle ${item.esPrioritario ? "activo" : ""}" title="Marcar como curso obligatorio / crítico">
                    ${item.esPrioritario ? "★ Obligatorio" : "☆ Opcional"}
                </button>
                <button type="button" class="btn-sec-modal">Secciones</button>
                <button type="button" class="btn-quitar" title="Quitar curso">✕</button>
            </div>
        `;
        div.querySelector(".btn-prio-toggle").addEventListener("click", () => togglePrioridadCurso(cursoId));
        div.querySelector(".btn-sec-modal").addEventListener("click", () => abrirModalSecciones(cursoId));
        div.querySelector(".btn-quitar").addEventListener("click", () => quitarCursoDeSeleccion(cursoId));
        cont.appendChild(div);
    });
}

function abrirModalSecciones(cursoId) {
    cursoIdModalActual = cursoId;
    const item = seleccionUsuario.get(cursoId);
    if (!item) return;

    const curso = item.curso;
    document.getElementById("modalSecTitulo").textContent = `${curso.codigo} - ${curso.nombre}`;

    const ordenMap = new Map();
    item.seccionesIdsOrdenadas.forEach((id, idx) => ordenMap.set(id, idx));

    const seccionesOrdenadas = [...curso.secciones].sort((a, b) => {
        const posA = ordenMap.has(a.id) ? ordenMap.get(a.id) : 999;
        const posB = ordenMap.has(b.id) ? ordenMap.get(b.id) : 999;
        return posA - posB;
    });

    const lista = document.getElementById("contenedorDragSecciones");
    lista.innerHTML = "";

    seccionesOrdenadas.forEach(sec => {
        const activa = item.seccionesIdsOrdenadas.includes(sec.id);
        const horariosTxt = sec.bloques.map(b =>
            `${DIAS_SEMANA[b.dia].slice(0, 3)} ${minAHora(b.inicioMinutos)}-${minAHora(b.finMinutos)}`
        ).join(", ");

        const row = document.createElement("div");
        row.className = "sec-item";
        row.draggable = true;
        row.dataset.secId = sec.id;
        row.innerHTML = `
            <input type="checkbox" class="chk-sec" ${activa ? "checked" : ""}>
            <span class="rank-tag">#1</span>
            <div>
                <strong>Sec. ${sec.codigoSeccion}</strong> · ${sec.profesor}<br>
                <small style="color:#64748b">${horariosTxt}</small>
            </div>
            <span class="peso-tag">w = 1.00</span>
        `;

        row.querySelector(".chk-sec").addEventListener("change", () => guardarOrdenDesdeModal());
        lista.appendChild(row);
    });

    habilitarDragAndDropModal(lista);
    recalcularPesosModal();
    document.getElementById("modalSecciones").classList.remove("hidden");
}

function cerrarModalSecciones() {
    guardarOrdenDesdeModal();
    document.getElementById("modalSecciones").classList.add("hidden");
    cursoIdModalActual = null;
}

function guardarOrdenDesdeModal() {
    if (cursoIdModalActual === null) return;
    const item = seleccionUsuario.get(cursoIdModalActual);
    if (!item) return;

    const rows = document.querySelectorAll("#contenedorDragSecciones .sec-item");
    const nuevasActivas = [];
    rows.forEach(r => {
        if (r.querySelector(".chk-sec").checked) {
            nuevasActivas.push(Number(r.dataset.secId));
        }
    });
    item.seccionesIdsOrdenadas = nuevasActivas;
    recalcularPesosModal();
    renderizarSeleccionados();
}

function recalcularPesosModal() {
    const item = seleccionUsuario.get(cursoIdModalActual);
    const alpha = (item && item.esPrioritario) ? 2.0 : 1.0;

    const rows = [...document.querySelectorAll("#contenedorDragSecciones .sec-item")];
    const activas = rows.filter(r => r.querySelector(".chk-sec").checked);
    const totalVi = activas.length;

    let rank = 1;
    rows.forEach(r => {
        const chk = r.querySelector(".chk-sec");
        const rankTag = r.querySelector(".rank-tag");
        const pesoTag = r.querySelector(".peso-tag");
        if (chk.checked) {
            const w = ((totalVi - rank + 1) / totalVi) * alpha;
            rankTag.textContent = `#${rank}`;
            pesoTag.textContent = `w = ${w.toFixed(2)}`;
            rank++;
        } else {
            rankTag.textContent = "-";
            pesoTag.textContent = "omitida";
        }
    });
}

function habilitarDragAndDropModal(container) {
    let dragged = null;
    container.addEventListener("dragstart", e => {
        if (e.target.classList.contains("sec-item")) {
            dragged = e.target;
            e.target.classList.add("dragging");
        }
    });
    container.addEventListener("dragend", e => {
        if (e.target.classList.contains("sec-item")) {
            e.target.classList.remove("dragging");
            dragged = null;
            guardarOrdenDesdeModal();
        }
    });
    container.addEventListener("dragover", e => {
        e.preventDefault();
        const after = [...container.querySelectorAll(".sec-item:not(.dragging)")].reduce((closest, child) => {
            const box = child.getBoundingClientRect();
            const offset = e.clientY - box.top - box.height / 2;
            if (offset < 0 && offset > closest.offset) return { offset, element: child };
            return closest;
        }, { offset: Number.NEGATIVE_INFINITY }).element;

        if (after == null) container.appendChild(dragged);
        else container.insertBefore(dragged, after);
    });
}

function actualizarCreditosUI() {
    const max = Number(document.getElementById("creditosMax").value) || 22;
    let suma = 0;
    seleccionUsuario.forEach(item => suma += item.curso.creditos);

    const badge = document.getElementById("badgeCreditos");
    badge.textContent = `${suma} / ${max} créd.`;
    badge.className = suma > max ? "badge-creditos warn" : "badge-creditos ok";
}

async function ejecutarOptimizacion() {
    const cursosPayload = [];
    seleccionUsuario.forEach((item, cursoId) => {
        if (item.seccionesIdsOrdenadas.length > 0) {
            cursosPayload.push({
                cursoId: cursoId,
                esPrioritario: item.esPrioritario,
                seccionesIdsOrdenadas: item.seccionesIdsOrdenadas
            });
        }
    });

    if (cursosPayload.length === 0) {
        alert("Selecciona al menos un curso con secciones activas.");
        return;
    }

    const payload = {
        creditosMaximos: Number(document.getElementById("creditosMax").value),
        topK: Number(document.getElementById("topK").value),
        cursos: cursosPayload
    };

    const res = await fetch("/api/horarios/optimizar", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(payload)
    });
    const data = await res.json();
    ultimaRespuesta = data;

    const r = data.resultado;
    document.getElementById("kpiClique").textContent = `${r.maxCursosLogrados} / ${r.cursosSolicitados} cursos`;
    document.getElementById("kpiPrioritarios").textContent = r.totalPrioritariosSolicitados > 0
        ? `${r.maxPrioritariosLogrados} / ${r.totalPrioritariosSolicitados} oblig.`
        : "Sin obligatorios";
    document.getElementById("kpiPoda").textContent = `${r.ramasPodadas} podas (${r.nodosEvaluados} eval.)`;
    document.getElementById("kpiTiempo").textContent = `${r.tiempoMs.toFixed(2)} ms`;

    renderizarSelectorRanking(r.topSoluciones);
    if (r.topSoluciones.length > 0) {
        mostrarSolucion(0);
    } else {
        dibujarGrillaBase();
        const alerta = document.getElementById("alertaSolucion");
        alerta.className = "alerta-warn";
        alerta.textContent = "Ningún curso cabe dentro del límite de créditos C_max especificado.";
    }
}

function renderizarSelectorRanking(soluciones) {
    const cont = document.getElementById("rankingSelector");
    cont.innerHTML = "";
    soluciones.forEach((sol, idx) => {
        const btn = document.createElement("button");
        btn.type = "button";
        btn.className = "pill" + (idx === 0 ? " active" : "");
        btn.textContent = `Opción #${idx + 1} (${sol.totalCursosIncluidos} cursos · ${sol.puntajePreferencia.toFixed(2)} pts)`;
        btn.onclick = () => {
            document.querySelectorAll(".pill").forEach(p => p.classList.remove("active"));
            btn.classList.add("active");
            mostrarSolucion(idx);
        };
        cont.appendChild(btn);
    });
}

function mostrarSolucion(index) {
    const sol = ultimaRespuesta.resultado.topSoluciones[index];
    const alerta = document.getElementById("alertaSolucion");

    let msg = `<strong>Horario #${index + 1}:</strong> ${sol.totalCursosIncluidos} cursos (${sol.totalCreditos} créditos) · ` +
        `Aptitud F(K) = ${sol.puntajePreferencia.toFixed(2)} · Tiempo muerto = ${sol.minutosMuertos} min.`;

    if (sol.totalCursosPrioritariosSolicitados > 0) {
        msg += ` · <strong>Obligatorios incluidos: ${sol.cursosPrioritariosIncluidos}/${sol.totalCursosPrioritariosSolicitados}</strong>.`;
    }

    if (sol.cursosPrioritariosOmitidos && sol.cursosPrioritariosOmitidos.length > 0) {
        alerta.className = "alerta-danger";
        msg += `<br>🚨 <strong>Alerta de conflicto crítico:</strong> Fue matemáticamente imposible incluir todos los cursos obligatorios por cruce mutuo entre ellos o porque superan C<sub>max</sub>. Obligatorios excluidos: <strong>${sol.cursosPrioritariosOmitidos.join(", ")}</strong>.`;
    } else if (sol.cursosOmitidos && sol.cursosOmitidos.length > 0) {
        alerta.className = "alerta-warn";
        msg += `<br>⚠️ <strong>Cursos regulares omitidos por C<sub>max</sub> o cruce horario:</strong> ${sol.cursosOmitidos.join(", ")}.`;
    } else {
        alerta.className = "alerta-info";
    }
    alerta.innerHTML = msg;

    dibujarGrillaBase();
    const colorPorCurso = {};
    let colorIdx = 0;

    sol.seccionesElegidas.forEach(sec => {
        if (!colorPorCurso[sec.cursoCodigo]) {
            colorPorCurso[sec.cursoCodigo] = PALETA_COLORES[colorIdx++ % PALETA_COLORES.length];
        }
        const color = colorPorCurso[sec.cursoCodigo];

        sec.bloques.forEach(b => {
            const horaInicio = Math.floor(b.inicioMinutos / 60);
            const duracionHoras = Math.max(1, Math.ceil((b.finMinutos - b.inicioMinutos) / 60));
            const celda = document.querySelector(`td[data-dia="${b.dia}"][data-hora="${horaInicio}"]`);
            if (celda) {
                const div = document.createElement("div");
                div.className = "bloque-clase" + (sec.esPrioritario ? " es-prio" : "");
                div.style.backgroundColor = color;
                div.style.height = `${duracionHoras * 32 - 4}px`;
                div.style.position = "absolute";
                div.style.inset = "2px";
                div.style.zIndex = "5";
                const badgePrio = sec.esPrioritario ? "★ OBLIG. · " : "";
                div.innerHTML = `<strong>${badgePrio}${sec.cursoCodigo} (${sec.codigoSeccion})</strong><br>${sec.profesor}<br>${minAHora(b.inicioMinutos)}-${minAHora(b.finMinutos)}`;
                celda.appendChild(div);
            }
        });
    });

    dibujarGrafoSVG(ultimaRespuesta.grafo, sol.seccionesElegidas);
}

function dibujarGrillaBase() {
    const tbody = document.getElementById("cuerpoGrilla");
    tbody.innerHTML = "";
    for (let h = 7; h <= 21; h++) {
        const tr = document.createElement("tr");
        const tdHora = document.createElement("td");
        tdHora.className = "hora-col";
        tdHora.textContent = `${String(h).padStart(2, "0")}:00`;
        tr.appendChild(tdHora);

        for (let d = 1; d <= 6; d++) {
            const td = document.createElement("td");
            td.dataset.dia = d;
            td.dataset.hora = h;
            tr.appendChild(td);
        }
        tbody.appendChild(tr);
    }
}

function dibujarGrafoSVG(grafoData, seccionesOptimas) {
    const svg = document.getElementById("svgGrafo");
    svg.innerHTML = "";
    const particiones = grafoData.particiones;
    const aristas = grafoData.aristas;
    if (!particiones || particiones.length === 0) return;

    const nodosOptimos = new Set(seccionesOptimas.map(s => s.idNodo));
    const width = Math.max(850, particiones.length * 170);
    const height = 520;
    svg.setAttribute("viewBox", `0 0 ${width} ${height}`);

    const coords = {};
    const colWidth = width / particiones.length;

    particiones.forEach((part, pIdx) => {
        const x = colWidth * pIdx + colWidth / 2;
        const esPrio = part[0].esPrioritario;
        const title = crearElementoSVG("text", {
            x, y: 28, "text-anchor": "middle", "font-size": "12", "font-weight": "bold",
            fill: esPrio ? "#b45309" : "#1e3a8a"
        });
        title.textContent = (esPrio ? "★ " : "") + part[0].cursoCodigo;
        svg.appendChild(title);

        const stepY = (height - 80) / (part.length + 1);
        part.forEach((nodo, nIdx) => {
            const y = 50 + stepY * (nIdx + 1);
            coords[nodo.idNodo] = { x, y, nodo };
        });
    });

    aristas.forEach(([u, v]) => {
        if (!coords[u] || !coords[v]) return;
        const enClique = nodosOptimos.has(u) && nodosOptimos.has(v);
        const line = crearElementoSVG("line", {
            x1: coords[u].x, y1: coords[u].y, x2: coords[v].x, y2: coords[v].y,
            stroke: enClique ? "#10b981" : "#cbd5e1",
            "stroke-width": enClique ? "3" : "1",
            "stroke-opacity": enClique ? "0.95" : "0.5"
        });
        svg.appendChild(line);
    });

    Object.values(coords).forEach(({ x, y, nodo }) => {
        const opt = nodosOptimos.has(nodo.idNodo);
        const g = crearElementoSVG("g", {});
        const circle = crearElementoSVG("circle", {
            cx: x, cy: y, r: opt ? 20 : 16,
            fill: opt ? "#10b981" : "#ffffff",
            stroke: opt ? "#047857" : (nodo.esPrioritario ? "#f59e0b" : "#64748b"),
            "stroke-width": opt ? "3" : (nodo.esPrioritario ? "2.5" : "2")
        });
        const label = crearElementoSVG("text", {
            x, y: y + 4, "text-anchor": "middle", "font-size": "11", "font-weight": "bold",
            fill: opt ? "#ffffff" : "#0f172a"
        });
        label.textContent = nodo.codigoSeccion;

        const sub = crearElementoSVG("text", {
            x, y: y + 31, "text-anchor": "middle", "font-size": "9.5", fill: "#475569"
        });
        sub.textContent = `w=${nodo.pesoNormalizado.toFixed(2)}`;

        g.appendChild(circle);
        g.appendChild(label);
        g.appendChild(sub);
        svg.appendChild(g);
    });
}

function crearElementoSVG(tag, attrs) {
    const el = document.createElementNS("http://www.w3.org/2000/svg", tag);
    for (const [k, v] of Object.entries(attrs)) el.setAttribute(k, v);
    return el;
}

function cambiarVista(vista) {
    document.getElementById("vistaHorario").classList.toggle("hidden", vista !== "horario");
    document.getElementById("vistaGrafo").classList.toggle("hidden", vista !== "grafo");
    document.getElementById("tabVistaHorario").classList.toggle("active", vista === "horario");
    document.getElementById("tabVistaGrafo").classList.toggle("active", vista === "grafo");
}

function minAHora(min) {
    const h = Math.floor(min / 60);
    const m = min % 60;
    return `${String(h).padStart(2, "0")}:${String(m).padStart(2, "0")}`;
}

function agregarSeccionModalBD() {
    const cont = document.getElementById("bdSeccionesContainer");
    const div = document.createElement("div");
    div.className = "bd-sec-card";
    div.innerHTML = `
        <div class="form-row">
            <label>Cód. Sección: <input type="text" class="bd-sec-cod" placeholder="A"></label>
            <label>Profesor: <input type="text" class="bd-sec-prof" placeholder="Dr. Gauss"></label>
        </div>
        <div class="bd-bloques" style="margin-top:6px;"></div>
        <button type="button" class="btn btn-secondary btn-add-b" style="color:#1e3a8a; border-color:#cbd5e1; margin-top:4px; font-size:0.75rem;">+ Bloque Horario</button>
    `;
    div.querySelector(".btn-add-b").onclick = () => agregarBloqueEnCard(div.querySelector(".bd-bloques"));
    agregarBloqueEnCard(div.querySelector(".bd-bloques"));
    cont.appendChild(div);
}

function agregarBloqueModalBD() { agregarSeccionModalBD(); }

function agregarBloqueEnCard(container) {
    const row = document.createElement("div");
    row.className = "form-row";
    row.style.marginTop = "4px";
    row.innerHTML = `
        <select class="b-dia" style="padding:4px;">
            <option value="1">Lunes</option><option value="2">Martes</option><option value="3">Miércoles</option>
            <option value="4">Jueves</option><option value="5">Viernes</option><option value="6">Sábado</option>
        </select>
        <input type="time" class="b-ini" value="08:00">
        <input type="time" class="b-fin" value="10:00">
    `;
    container.appendChild(row);
}

async function guardarCursoEnBD() {
    const ciclo = document.getElementById("bdCiclo").value;
    const codigo = document.getElementById("bdCodigo").value;
    const nombre = document.getElementById("bdNombre").value;
    const creditos = Number(document.getElementById("bdCreditos").value);

    const secciones = [];
    document.querySelectorAll(".bd-sec-card").forEach(card => {
        const codigoSeccion = card.querySelector(".bd-sec-cod").value;
        const profesor = card.querySelector(".bd-sec-prof").value;
        const bloques = [];
        card.querySelectorAll(".bd-bloques .form-row").forEach(r => {
            const dia = Number(r.querySelector(".b-dia").value);
            const [hi, mi] = r.querySelector(".b-ini").value.split(":").map(Number);
            const [hf, mf] = r.querySelector(".b-fin").value.split(":").map(Number);
            bloques.push({ dia, inicioMinutos: hi * 60 + mi, finMinutos: hf * 60 + mf });
        });
        if (codigoSeccion && bloques.length > 0) secciones.push({ codigoSeccion, profesor, bloques });
    });

    const res = await fetch("/api/horarios/cursos", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ ciclo, codigo, nombre, creditos, secciones })
    });
    if (res.ok) {
        document.getElementById("modalBD").classList.add("hidden");
        document.getElementById("bdSeccionesContainer").innerHTML = "";
        await cargarCatalogoDesdeBD();
    } else {
        const err = await res.json();
        alert(err.error || "Error al guardar curso");
    }
}