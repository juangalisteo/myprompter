/* MyPrompter para PC · las hojas de la ventana.
   Copyright (C) 2026 Juan Bautista Galisteo Marqués y juanmacasado. Licencia GPL-3.0 o posterior. */
"use strict";

const el = id => document.getElementById(id);
const hoja = el("hoja");
let estado = null, ver = "inicio", lector = null, abierto = null, tiempo = 60, pintado = "", cual = "grabar";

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
/** Aviso corto abajo. Con «deshacer», lleva un botón para volver atrás. */
function avisar(texto, deshacer) {
  const [letras, boton] = el("aviso").children;
  letras.textContent = texto;
  boton.hidden = !deshacer;
  boton.onclick = () => { el("aviso").classList.remove("sale"); deshacer(); };
  el("aviso").classList.add("sale");
  clearTimeout(avisar.fin);
  avisar.fin = setTimeout(() => el("aviso").classList.remove("sale"), deshacer ? 6000 : 2600);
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

  el("carpeta").lastElementChild.textContent =
    { guiones: "Carpeta • Guiones", videos: "Carpeta • Vídeos" }[ver] || "Carpeta";

  // Solo se rehace si ha cambiado algo de lo que se ve.
  const ahora = JSON.stringify([ver, cual, estado.guiones, estado.videos, new Date().toDateString()]);
  if (ahora === pintado) return;
  pintado = ahora;
  const donde = hoja.scrollTop, trozos = [];
  if (ver === "inicio") trozos.push(portada());
  if (ver !== "videos") trozos.push(titular(), rejilla("guiones", estado.guiones.filter(g => g.hecho === (cual === "hechos")), fichaGuion,
    cual === "hechos" ? "Aquí salen los que ya has grabado con el móvil" : "Aún no tienes guiones"));
  if (ver !== "guiones") trozos.push(pieza("h2", "", "Mis vídeos"), rejilla("videos", estado.videos, fichaVideo, "Aún no tienes vídeos"));
  cerrarMenu();
  hoja.replaceChildren(...trozos);
  hoja.scrollTop = donde;
}

function titular() {
  const hechos = estado.guiones.filter(g => g.hecho).length;
  const pestana = (id, texto) => {
    const b = pieza("button", "", texto);
    b.setAttribute("aria-pressed", cual === id);
    b.onclick = () => { cual = id; pintar(); };
    return b;
  };
  return pieza("div", "titular", pieza("h2", "", "Mis guiones"), pieza("div", "pestanas",
    pestana("grabar", `Por grabar (${estado.guiones.length - hechos})`), pestana("hechos", `Hechos (${hechos})`)));
}

function rejilla(clase, lista, ficha, nada) {
  return lista.length ? pieza("div", `rejilla ${clase}`, ...lista.map(ficha)) : pieza("p", "nada", nada);
}

function portada() {
  // Asoman tres guiones, de los que llenan la hoja; si faltan, otros párrafos de esos mismos.
  const largos = estado.guiones.map(g => g.texto).filter(t => t.length > 90);
  const frases = [...largos, ...largos.flatMap(t => t.split("\n\n").slice(1).filter(p => p.length > 90))].slice(0, 3);
  const nombre = pieza("span");
  nombre.innerHTML = My.name();
  const boton = pieza("button", "my-card", nombre.firstChild, pieza("span", "my-plus", icono("mas")),
    pieza("span", "my-words", pieza("b", "", "Vídeo nuevo"), pieza("small", "", "Escribe, lee y graba")),
    pieza("span", "my-fan", ...frases.map(f => pieza("span", "", ...resaltar(f.slice(0, 220), 3, estado.guiones.map(g => g.texto).find(t => t.includes(f)))))));
  boton.onclick = () => editar(null);
  return boton;
}

function fichaGuion(g) {
  const tapa = pieza("button", "tapa", pieza("p", "", ...resaltar(g.texto.slice(0, 260), 2, g.texto)), pieza("small", "", reloj(Math.ceil(segundosDe(g.texto)))));
  tapa.onclick = () => editar(g.archivo);
  const leer = pieza("button", "", icono("play"));
  leer.title = "Leer";
  leer.onclick = () => ponerse(g);
  leer.hidden = !g.texto;
  return conMenu(pieza("article", "ficha", tapa, pieza("div", "pie", pieza("div", "", pieza("b", "", g.titulo), pieza("small", "", cuando(g.fecha))), leer)), [
    ["editar", "Editar", () => editar(g.archivo)],
    ["copiar", "Copiar texto", () => navigator.clipboard.writeText(g.texto).then(() => avisar("Texto copiado"), () => avisar("No se ha podido copiar"))],
    ["papelera", "Eliminar", () => eliminarGuion(g.archivo)],
  ]);
}

function fichaVideo(v) {
  // MyPrompter_20261228_035710.mp4: el nombre del guion y cuándo se grabó.
  const titulo = v.archivo.replace(/(_\d{8}_\d{6})?\.mp4$/i, "").replaceAll("_", " ");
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
  return conMenu(pieza("article", "ficha", tapa, pieza("div", "pie", pieza("div", "", pieza("b", "", titulo), pieza("small", "", cuando(v.fecha))))), [
    ["play", "Ver", tapa.onclick],
    ["papelera", "Eliminar", () => eliminarVideo(v.archivo)],
  ]);
}

// --- El menú de cada tarjeta: con los tres puntos o con el botón derecho ---

function conMenu(ficha, opciones) {
  const boton = pieza("button", "mas-cosas", icono("puntos"));
  boton.title = "Más opciones";
  boton.setAttribute("aria-haspopup", "menu");
  boton.onclick = e => { e.stopPropagation(); const r = boton.getBoundingClientRect(); abrirMenu(boton, opciones, r.left, r.bottom + 6); };
  ficha.oncontextmenu = e => { e.preventDefault(); abrirMenu(boton, opciones, e.clientX, e.clientY); };
  ficha.append(boton);
  return ficha;
}
function abrirMenu(boton, opciones, x, y) {
  const menu = el("menu"), eraEste = boton.getAttribute("aria-expanded") === "true";
  cerrarMenu();
  if (eraEste) return;
  menu.replaceChildren(...opciones.map(([dibujo, texto, accion]) => {
    const b = pieza("button", dibujo === "papelera" ? "peligro" : "", icono(dibujo), texto);
    b.setAttribute("role", "menuitem");
    b.onclick = () => { cerrarMenu(); accion(); };
    return b;
  }));
  menu.hidden = false;
  boton.setAttribute("aria-expanded", "true");
  menu.style.left = Math.max(8, Math.min(x, innerWidth - menu.offsetWidth - 8)) + "px";
  menu.style.top = Math.max(8, Math.min(y, innerHeight - menu.offsetHeight - 8)) + "px";
  menu.firstChild.focus({ preventScroll: true });
}
function cerrarMenu() {
  el("menu").hidden = true;
  document.querySelector(".mas-cosas[aria-expanded]")?.removeAttribute("aria-expanded");
}
// Tocar en otro lado solo lo quita: no abre lo que haya debajo.
let tragar = false;
addEventListener("pointerdown", e => {
  tragar = !el("menu").hidden && !e.target.closest("#menu, .mas-cosas") && e.button === 0;
  if (!e.target.closest("#menu, .mas-cosas")) cerrarMenu();
}, true);
addEventListener("click", e => { if (tragar) { e.stopPropagation(); e.preventDefault(); tragar = false; } }, true);
addEventListener("keydown", e => {
  if (el("menu").hidden) return;
  if (e.key === "Escape") cerrarMenu();
  const salto = { ArrowDown: 1, ArrowUp: -1 }[e.key];
  if (salto) {
    e.preventDefault();
    const todos = [...el("menu").children];
    todos[(todos.indexOf(document.activeElement) + salto + todos.length) % todos.length].focus();
  }
});
addEventListener("resize", cerrarMenu);
hoja.addEventListener("scroll", cerrarMenu);

async function eliminarGuion(archivo) {
  try {
    const { cual } = await pedir("/eliminar", { archivo });
    avisar("Guion eliminado", () => pedir("/deshacer", { cual }).catch(() => avisar("No se ha podido deshacer")));
    return true;
  } catch { avisar("No se ha podido eliminar"); }
}
function eliminarVideo(archivo) {
  el("borrar").showModal();
  for (const b of el("borrar").querySelectorAll("button"))
    b.onclick = () => {
      el("borrar").close();
      if (b.value === "si") pedir("/eliminar", { archivo }).then(() => avisar("Vídeo eliminado"), () => avisar("No se ha podido eliminar"));
    };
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
  let datos = { titulo: "", texto: "", segundos: 60 };
  try {
    if (archivo) datos = await pedir("/guion?archivo=" + encodeURIComponent(archivo));
  } catch { return avisar("No se ha podido abrir"); }
  abierto = { archivo, ...datos };
  el("ed-titulo").value = datos.titulo;
  el("ed-texto").value = datos.texto;
  tiempo = datos.segundos;
  el("ed-eliminar").hidden = !archivo;
  el("editor").hidden = false;
  el("ed-texto").scrollTop = 0;
  el(archivo ? "ed-texto" : "ed-titulo").focus();
  el("ed-texto").setSelectionRange(0, 0);
  repasar();
}
const cambiado = () => tiempo !== abierto.segundos || el("ed-titulo").value !== abierto.titulo || el("ed-texto").value !== abierto.texto;
function repasar() {
  const texto = el("ed-texto").value;
  el("ed-guardar").disabled = !texto.trim() || !cambiado();
  el("ed-leer").disabled = !texto.trim();
}
async function guardar() {
  const titulo = el("ed-titulo").value, texto = el("ed-texto").value, segundos = tiempo;
  try {
    const { archivo, titulo: queda } = await pedir("/guion", { archivo: abierto.archivo, titulo, texto, segundos });
    if (!abierto.archivo) cual = "grabar";
    // El título es el nombre del archivo: sale ya sin los signos que Windows no admite.
    if (el("ed-titulo").value === titulo) el("ed-titulo").value = queda;
    abierto = { archivo, titulo: queda, texto, segundos };
    el("ed-eliminar").hidden = false;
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

/** Una rueda de números, como la del despertador: con la del ratón, arrastrando, con un clic,
    con las flechas o, tocando el número del centro, escribiéndolo. */
class Rueda {
  static ALTO = 46;
  constructor(caja, vueltas) {
    Object.assign(this, { caja, vueltas, sitio: 0, meta: 0, escrito: "" });
    this.filas = Array.from({ length: 5 }, () => caja.appendChild(document.createElement("span")));
    let agarre = null, girado = 0;
    caja.onwheel = e => {
      e.preventDefault();
      girado += e.deltaMode ? e.deltaY * 40 : e.deltaY;
      if (Math.abs(girado) < 40) return;
      this.mover(Math.sign(girado));
      girado = 0;
    };
    caja.onpointerdown = e => { caja.setPointerCapture(e.pointerId); agarre = { y: e.clientY, sitio: this.sitio, movido: false }; };
    caja.onpointermove = e => {
      if (!agarre) return;
      const lejos = agarre.y - e.clientY;
      if (Math.abs(lejos) > 4 && !agarre.movido) { agarre.movido = true; this.dejar(); }
      if (agarre.movido) { this.sitio = this.dentro(agarre.sitio + lejos / Rueda.ALTO); this.meta = Math.round(this.sitio); this.pintar(); }
    };
    caja.onpointerup = e => {
      const fila = Math.floor((e.clientY - caja.getBoundingClientRect().top) / Rueda.ALTO) - 1;
      if (agarre && !agarre.movido) fila ? this.mover(fila) : this.escribir("");
      agarre = null;
      this.animar();
    };
    caja.onpointercancel = () => { agarre = null; this.animar(); };
    caja.onkeydown = e => {
      const salto = { ArrowDown: 1, ArrowUp: -1 }[e.key];
      if (salto) { e.preventDefault(); this.mover(salto); }
      if (/^\d$/.test(e.key)) this.escribir(this.escrito.length < 2 ? this.escrito + e.key : e.key);
      if (e.key === "Backspace") this.escribir(this.escrito.slice(0, -1));
    };
    caja.onblur = () => this.dejar();
  }
  dentro(n) { return this.vueltas ? n : Math.min(59, Math.max(0, n)); }
  get valor() { return (this.meta % 60 + 60) % 60; }
  poner(n) { this.sitio = this.meta = n; this.pintar(); }
  /** El número del centro, en rojo mientras se escribe. */
  escribir(cifras) {
    this.escrito = cifras;
    this.caja.classList.add("escribe");
    if (cifras) { cancelAnimationFrame(this.latido); this.poner(Math.min(59, Number(cifras))); }
  }
  dejar() { this.escrito = ""; this.caja.classList.remove("escribe"); }
  mover(n) { this.dejar(); this.meta = this.dentro(this.meta + n); this.animar(); }
  animar() {
    cancelAnimationFrame(this.latido);
    const falta = this.meta - this.sitio;
    this.sitio = Math.abs(falta) < .01 ? this.meta : this.sitio + falta * .25;
    this.pintar();
    if (this.sitio !== this.meta) this.latido = requestAnimationFrame(() => this.animar());
  }
  pintar() {
    this.filas.forEach((fila, i) => {
      const n = Math.round(this.sitio) + i - 2, lejos = Math.min(1, Math.abs(n - this.sitio));
      fila.textContent = this.vueltas ? String((n % 60 + 60) % 60).padStart(2, "0") : n >= 0 && n < 60 ? n : "";
      fila.style.transform = `translateY(${(n - this.sitio) * Rueda.ALTO}px) scale(${1 - .2 * lejos})`;
      fila.style.opacity = 1 - .7 * lejos;
      fila.classList.toggle("centro", lejos < .5);
    });
    this.caja.setAttribute("aria-valuenow", this.valor);
  }
}
const [minutos, segundos] = [...document.querySelectorAll(".rueda")].map((caja, i) => new Rueda(caja, i === 1));
const ponerTiempo = si => {
  if (si) tiempo = minutos.valor * 60 + segundos.valor || tiempo;
  el("tiempo").close();
  repasar();
};
el("ed-reloj").onclick = () => {
  minutos.poner(Math.floor(tiempo / 60));
  segundos.poner(tiempo % 60);
  el("tiempo").showModal();
};
for (const b of el("tiempo").querySelectorAll("button")) b.onclick = () => ponerTiempo(b.value === "si");
el("tiempo").onkeydown = e => { if (e.key === "Enter" && e.target.classList.contains("rueda")) { e.preventDefault(); ponerTiempo(true); } };
el("ed-volver").onclick = volverDelEditor;
el("ed-eliminar").onclick = async () => { if (await eliminarGuion(abierto.archivo)) cerrarEditor(); };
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
  if (el("editor").hidden || lector || el("dudas").open || el("tiempo").open) return;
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

/** El texto de un archivo, también si lo guardó un programa antiguo de Windows. */
function descifrar(datos) {
  try { return new TextDecoder("utf-8", { fatal: true }).decode(datos); } catch { return new TextDecoder("windows-1252").decode(datos); }
}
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
    else try { await pedir("/soltar", { nombre: archivo.name, contenido: descifrar(await archivo.arrayBuffer()) }); } catch { mal++; }
  if (mal) avisar("Solo valen archivos .md");
});

const vivo = new EventSource("/vivo");
vivo.onmessage = e => { estado = JSON.parse(e.data); pintar(); };

// --- Lo común de los programas de My: el nombre, el engranaje y los ajustes ---
document.querySelector(".marca").innerHTML = My.mark(16);
My.start({ version: "2.1.0", authors: "Juan Galisteo y juanmacasado" });
