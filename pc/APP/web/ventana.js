/* MyPrompter para PC · las hojas de la ventana.
   Copyright (C) 2026 Juan Bautista Galisteo Marqués y juanmacasado. Licencia GPL-3.0 o posterior. */
"use strict";

const el = id => document.getElementById(id);
const hoja = el("hoja");
let estado = null, ver = "inicio", lector = null, abierto = null, pintado = "";

/** Crea una pieza de la página. Los textos entran siempre como texto. */
function pieza(tipo, clase, ...dentro) {
  const p = document.createElement(tipo);
  if (clase) p.className = clase;
  p.append(...dentro);
  return p;
}
function icono(cual) {
  const caja = document.createElement("span");
  caja.innerHTML = `<svg><use href="#i-${cual}"/></svg>`;
  return caja.firstChild;
}
async function pedir(ruta, datos) {
  const r = await fetch(ruta, datos && { method: "POST", body: JSON.stringify(datos) });
  if (!r.ok) throw new Error(r.status);
  return r.json();
}
function avisar(texto) {
  el("aviso").textContent = texto;
  el("aviso").classList.add("sale");
  clearTimeout(avisar.fin);
  avisar.fin = setTimeout(() => el("aviso").classList.remove("sale"), 2600);
}

function cuando(fecha) {
  const d = new Date(fecha * 1000), hoy = new Date();
  const hora = d.toLocaleTimeString("es", { hour: "numeric", minute: "2-digit" });
  const dias = Math.round((new Date(hoy).setHours(0, 0, 0, 0) - new Date(d).setHours(0, 0, 0, 0)) / 864e5);
  if (dias === 0) return `Hoy, ${hora}`;
  if (dias === 1) return `Ayer, ${hora}`;
  return d.toLocaleDateString("es", { day: "numeric", month: "short", ...(d.getFullYear() !== hoy.getFullYear() && { year: "numeric" }) });
}

// --- Las hojas ---

function pintar() {
  if (!estado) return;
  const movil = el("movil"), { codigo } = estado;
  movil.className = codigo ? "codigo" : estado.movil === "si" ? "si" : "";
  movil.lastElementChild.textContent = codigo ? `Código: ${codigo.slice(0, 3)} ${codigo.slice(3)}`
    : estado.movil === "sin red" ? "Sin conexión" : "Móvil";
  movil.title = estado.movil === "si" ? "Móvil conectado" : "Móvil sin conectar";
  for (const b of document.querySelectorAll("nav [data-ver]"))
    b.dataset.ver === ver ? b.setAttribute("aria-current", "page") : b.removeAttribute("aria-current");

  // Solo se rehace si ha cambiado algo de lo que se ve.
  const ahora = JSON.stringify([ver, estado.guiones, estado.videos, new Date().toDateString()]);
  if (ahora === pintado) return;
  pintado = ahora;
  const donde = hoja.scrollTop, trozos = [];
  if (ver === "inicio") trozos.push(portada());
  if (ver !== "videos") trozos.push(pieza("h2", "", "Mis guiones"), rejilla("guiones", estado.guiones, fichaGuion, "Aún no tienes guiones"));
  if (ver !== "guiones") trozos.push(pieza("h2", "", "Mis vídeos"), rejilla("videos", estado.videos, fichaVideo, "Aún no tienes vídeos"));
  hoja.replaceChildren(...trozos);
  hoja.scrollTop = donde;
}

function rejilla(clase, lista, ficha, nada) {
  return lista.length ? pieza("div", `rejilla ${clase}`, ...lista.map(ficha)) : pieza("p", "nada", nada);
}

/** En las tarjetas, la palabra de más peso de cada frase va en rojo. El guion no cambia. */
function resaltar(texto, cuantas) {
  const trozos = [];
  for (const frase of texto.match(/[^.!?…]+[.!?…]*\s*/g) || [texto]) {
    const palabras = frase.replace(/\S+/, "").match(/\p{L}{7,}/gu) || [];
    const elegida = cuantas > 0 && palabras.reduce((a, b) => b.length > a.length ? b : a, "");
    if (!elegida) { trozos.push(frase); continue; }
    const donde = frase.indexOf(elegida);
    trozos.push(frase.slice(0, donde), pieza("em", "", elegida), frase.slice(donde + elegida.length));
    cuantas--;
  }
  return trozos;
}

function portada() {
  const frases = estado.guiones.filter(g => g.texto).slice(0, 3).map(g => g.texto);
  while (frases.length && frases.length < 3) frases.push(frases[0]);
  const boton = pieza("button", "portada", pieza("span", "mas", icono("mas")),
    pieza("span", "", pieza("b", "", "Guion nuevo"), pieza("small", "", "Escríbelo o arrastra un .md")),
    pieza("span", "abanico", ...frases.map(f => pieza("span", "", ...resaltar(f.slice(0, 220), 3)))));
  boton.onclick = () => editar(null);
  return boton;
}

function fichaGuion(g) {
  const tapa = pieza("button", "tapa", pieza("p", "", ...resaltar(g.texto.slice(0, 260), 2)), pieza("small", "", reloj(Math.ceil(segundosDe(g.texto)))));
  tapa.onclick = () => editar(g.archivo);
  const leer = pieza("button", "", icono("play"));
  leer.title = "Leer";
  leer.onclick = () => ponerse(g);
  leer.hidden = !g.texto;
  return pieza("article", "ficha", tapa, pieza("div", "pie", pieza("div", "", pieza("b", "", g.titulo), pieza("small", "", cuando(g.fecha))), leer));
}

function fichaVideo(v) {
  // MyPrompter_20261228_035710.mp4: el nombre del guion y cuándo se grabó.
  const partes = v.archivo.match(/^(.+)_(\d{4})(\d\d)(\d\d)_(\d\d)(\d\d)(\d\d)\.mp4$/i);
  const titulo = partes ? partes[1].replaceAll("_", " ") : v.archivo.replace(/\.mp4$/i, "");
  const fecha = partes ? new Date(partes[2], partes[3] - 1, ...partes.slice(4)).getTime() / 1000 : v.fecha;
  const dura = pieza("small", "", ""), tapa = pieza("button", "tapa", dura);
  dura.hidden = true;
  tapa.title = titulo;
  miniatura(v).then(m => {
    if (!m) return;
    tapa.style.backgroundImage = `url(${m.foto})`;
    dura.textContent = reloj(m.dura);
    dura.hidden = false;
  });
  tapa.onclick = () => {
    const video = el("cine").querySelector("video");
    video.src = "/video/" + encodeURIComponent(v.archivo);
    el("cine").showModal();
    video.play().catch(() => {});
  };
  return pieza("article", "ficha", tapa, pieza("div", "pie", pieza("div", "", pieza("b", "", titulo), pieza("small", "", cuando(fecha)))));
}

// Las miniaturas se sacan de una en una, para no pedir todos los vídeos a la vez.
const miniaturas = new Map();
let cola = Promise.resolve();
function miniatura(v) {
  const clave = `mini ${v.archivo} ${v.bytes}`;
  if (!miniaturas.has(clave)) {
    let guardada = null;
    try { guardada = JSON.parse(localStorage.getItem(clave)); } catch {}
    miniaturas.set(clave, guardada ? Promise.resolve(guardada) : cola = cola.then(() => sacar(v)).then(m => {
      try { if (m) localStorage.setItem(clave, JSON.stringify(m)); } catch {}
      return m;
    }));
  }
  return miniaturas.get(clave);
}
function sacar(v) {
  return new Promise(listo => {
    const video = document.createElement("video");
    let dura = 0;
    const acabar = m => { clearTimeout(tope); video.removeAttribute("src"); video.load(); listo(m); };
    const tope = setTimeout(() => acabar(null), 15000);
    video.muted = true;
    video.preload = "auto";
    video.onloadedmetadata = () => { dura = video.duration; video.currentTime = Math.min(1, dura / 2); };
    video.onseeked = () => {
      const lienzo = document.createElement("canvas");
      lienzo.width = 360;
      lienzo.height = Math.round(360 * video.videoHeight / video.videoWidth) || 640;
      lienzo.getContext("2d").drawImage(video, 0, 0, lienzo.width, lienzo.height);
      acabar({ foto: lienzo.toDataURL("image/jpeg", .82), dura });
    };
    video.onerror = () => acabar(null);
    video.src = "/video/" + encodeURIComponent(v.archivo);
  });
}

// --- Escribir ---

async function editar(archivo) {
  let datos = { titulo: "", texto: "" };
  try {
    if (archivo) datos = await pedir("/guion?archivo=" + encodeURIComponent(archivo));
  } catch { return avisar("No se ha podido abrir"); }
  abierto = { archivo, ...datos };
  el("ed-titulo").value = datos.titulo;
  el("ed-texto").value = datos.texto;
  el("editor").hidden = false;
  el("ed-texto").scrollTop = 0;
  el(archivo ? "ed-texto" : "ed-titulo").focus();
  el("ed-texto").setSelectionRange(0, 0);
  repasar();
}
const cambiado = () => el("ed-titulo").value !== abierto.titulo || el("ed-texto").value !== abierto.texto;
function repasar() {
  const texto = el("ed-texto").value;
  el("ed-dura").textContent = texto.trim() ? reloj(Math.ceil(segundosDe(texto))) : "";
  el("ed-guardar").disabled = !texto.trim() || !cambiado();
  el("ed-leer").disabled = !texto.trim();
}
async function guardar() {
  const titulo = el("ed-titulo").value, texto = el("ed-texto").value;
  try {
    const { archivo } = await pedir("/guion", { archivo: abierto.archivo, titulo, texto });
    abierto = { archivo, titulo, texto };
    repasar();
    return true;
  } catch {
    avisar("No se ha podido guardar");
    return false;
  }
}
function cerrarEditor() {
  el("editor").hidden = true;
  abierto = null;
}
function volverDelEditor() {
  cambiado() && el("ed-texto").value.trim() ? el("dudas").showModal() : cerrarEditor();
}
el("ed-titulo").oninput = el("ed-texto").oninput = repasar;
el("ed-titulo").onkeydown = e => { if (e.key === "Enter") el("ed-texto").focus(); };
el("ed-volver").onclick = volverDelEditor;
el("ed-guardar").onclick = async () => { if (await guardar()) cerrarEditor(); };
el("ed-leer").onclick = async () => {
  if (cambiado() && !await guardar()) return;
  // Se lee ya sin las marcas, tal como lo ve el móvil.
  try { ponerse(await pedir("/guion?limpio=1&archivo=" + encodeURIComponent(abierto.archivo))); } catch { avisar("No se ha podido abrir"); }
};
for (const b of el("dudas").querySelectorAll("button"))
  b.onclick = async () => {
    el("dudas").close();
    if (b.value === "no" || await guardar()) cerrarEditor();
  };
addEventListener("keydown", e => {
  if (el("editor").hidden || lector || el("dudas").open) return;
  if (e.key === "Escape") { e.preventDefault(); volverDelEditor(); }
  if (e.ctrlKey && e.key.toLowerCase() === "s") { e.preventDefault(); if (!el("ed-guardar").disabled) guardar(); }
});

// --- Leer ---

function ponerse(g) {
  lector ||= new Teleprompter(g, estado.velocidad, cual => pedir("/velocidad", { cual }).catch(() => {}), () => { lector = null; });
}

// --- El menú y lo demás ---

for (const b of document.querySelectorAll("nav [data-ver]"))
  b.onclick = () => { ver = b.dataset.ver; pintar(); hoja.scrollTop = 0; };
el("carpeta").onclick = () => pedir("/carpeta", { cual: ver }).catch(() => avisar("No se ha podido abrir"));
el("movil").onclick = () => pedir("/movil", { tocar: 1 }).catch(() => {});

const cine = el("cine");
cine.onclick = e => { if (e.target === cine || e.target.closest("button")) cine.close(); };
cine.onclose = () => { const v = cine.querySelector("video"); v.pause(); v.removeAttribute("src"); v.load(); };

let encima = 0;
const conArchivos = e => e.dataTransfer?.types.includes("Files") && !lector;
addEventListener("dragenter", e => { if (conArchivos(e)) { encima++; el("soltar").hidden = false; } });
addEventListener("dragleave", e => { if (conArchivos(e) && --encima <= 0) { encima = 0; el("soltar").hidden = true; } });
addEventListener("dragover", e => e.preventDefault());
addEventListener("drop", async e => {
  e.preventDefault();
  encima = 0;
  el("soltar").hidden = true;
  if (!conArchivos(e)) return;
  let mal = 0;
  for (const archivo of [...e.dataTransfer.files])
    if (!/\.md$/i.test(archivo.name)) mal++;
    else try { await pedir("/soltar", { nombre: archivo.name, contenido: await archivo.text() }); } catch { mal++; }
  if (mal) avisar("Solo valen archivos .md");
});

const vivo = new EventSource("/vivo");
vivo.onmessage = e => { estado = JSON.parse(e.data); pintar(); };
