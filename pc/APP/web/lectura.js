/* MyPrompter para PC · cómo se parte el texto y el teleprompter en horizontal.
   Copyright (C) 2026 Juan Bautista Galisteo Marqués y juanmacasado. Licencia GPL-3.0 o posterior. */
"use strict";

const POR_MINUTO = 150;
const PAREJAS = 2; // Cuánto importa que las líneas midan lo mismo.
// Palabras que piden la siguiente: una línea no debe acabar en ellas.
const ENLACES = new Set(`a ante bajo con contra de del desde durante en entre hacia hasta para por según sin
sobre tras al el la los las lo un una unos unas y e o u ni que si no mi mis tu tus su sus me te se le les
nos os muy más tan como cuando donde pero aunque porque es son ha he has han hay este esta estos estas
ese esa esos esas cada todo toda todos todas qué cómo cuál quién`.split(/\s+/));

// «aprendido a / comprenderte»: la «a» se queda arriba y la línea siguiente empieza por el verbo.
const VERBO = /[aeií]r(me|te|se|l[aeo]s?|nos|os)*[^\p{L}]*$/iu;

/** Parte el texto en líneas que quepan y se lean bien: parecidas de largo, sin palabras
    sueltas y sin acabar en «el», «de» o «a». Respeta los saltos y las líneas vacías. */
function repartir(texto, mide, ancho) {
  return texto.split("\n").flatMap(p => partir(p.split(/\s+/).filter(Boolean), mide, ancho));
}

function partir(palabras, mide, ancho) {
  const total = palabras.length;
  if (!total) return [""];
  // mejor[i]: lo que cuesta repartir desde la palabra i, y dónde acaba esa línea.
  const mejor = Array(total + 1).fill([0, total]);
  for (let i = total - 1; i >= 0; i--) {
    let elegida = null;
    for (let fin = i + 1; fin <= total; fin++) {
      const largo = mide(palabras.slice(i, fin).join(" "));
      if (largo > ancho && fin > i + 1) break;
      let coste = .3 + PAREJAS * Math.max(0, 1 - largo / ancho) ** 2;
      const ultima = palabras[fin - 1];
      if (fin < total) {
        if (ultima.toLowerCase() === "a" && VERBO.test(palabras[fin])) coste -= .12;
        else if (palabras[fin].toLowerCase() === "a" && VERBO.test(palabras[fin + 1] || "")) coste += .8;
        else if (ENLACES.has(ultima.toLowerCase().replace(/^[¿¡«"'(]+|[¿¡«"'(]+$/g, ""))) coste += .8;
        else if (/[.,;:?!…»)]$/.test(ultima)) coste -= .12;
      } else if (i > 0 && fin - i === 1) coste += .6;
      coste += mejor[fin][0];
      if (!elegida || coste < elegida[0]) elegida = [coste, fin];
    }
    mejor[i] = elegida;
  }
  const lineas = [];
  for (let i = 0; i < total; i = mejor[i][1]) lineas.push(palabras.slice(i, mejor[i][1]).join(" "));
  return lineas;
}

// --- El agente de las palabras: lee el guion entero y decide cuál importa en cada frase ---

/** Lo que comparten las palabras de una familia: comprender, comprenderte y comprensión. */
const familia = palabra => palabra.toLowerCase().normalize("NFD").replace(/\p{M}/gu, "").slice(0, 6);
const conSentido = texto => [...texto.matchAll(/\p{L}+/gu)].filter(p => p[0].length >= 4 && !ENLACES.has(p[0].toLowerCase()));

/** Cuántas veces sale cada familia en el guion: las que más se repiten son su tema. */
function temas(guion) {
  const veces = new Map();
  for (const [palabra] of conSentido(guion)) veces.set(familia(palabra), (veces.get(familia(palabra)) || 0) + 1);
  return veces;
}

/** Palabras que solo acompañan: valen si en la frase no hay otra. */
const RELLENO = new Set(`propio propia propios propias comienza comienzan comenzar empieza empezar puede puedes pueden poder debes deben debería también solamente solo algo nada mucho mucha muchos muchas tiene tienes tienen hacer hace manera forma ahora después entonces
está están estás estar estaba estaban estabas estamos estoy será serán sería fuera fueron sido siendo había tenía haber contigo conmigo consigo nosotros vosotros ellos ellas usted ustedes alguien nadie otro otra otros otras nuestro nuestra nuestros nuestras suyo suya aquí allí siempre nunca`.split(/\s+/));

/** Pesa más la del tema; después, la más larga. Las acabadas en «-mente», menos. */
const peso = (palabra, veces) => RELLENO.has(palabra.toLowerCase()) ? 0
  : 5 * (veces.get(familia(palabra)) || 1) + palabra.length - (/mente$/i.test(palabra) ? 6 : 0);

/** Cuando alguien se presenta: «soy Juan», «soy Juan Galisteo». El nombre va con mayúscula, así que «soy consciente» no cuenta. */
const PRESENTACION = /(?<!\p{L})[Ss]oy(\s+\p{Lu}\p{Ll}+)+(?!\p{L})/gu;

/** El texto, con la palabra importante de cada frase en rojo y, si alguien se presenta, su «soy» con el nombre. El guion no cambia. Igual que en el móvil (Agente.kt). */
function resaltar(texto, cuantas = Infinity, guion = texto) {
  const trozos = [], veces = temas(guion);
  for (const frase of texto.match(/[^.!?…]+[.!?…]*|[.!?…]+/g) || []) {
    const palabras = conSentido(frase);
    const rojas = [...frase.matchAll(PRESENTACION)].map(p => [p.index, p.index + p[0].length]);
    if (!palabras.length && !rojas.length || cuantas-- <= 0) { trozos.push(frase); continue; }
    if (palabras.length) {
      // La primera de la frase solo vale si no hay otra.
      const primera = frase.search(/\p{L}/u), otras = palabras.filter(p => p.index !== primera);
      const validas = otras.length ? otras : palabras;
      const mejor = validas.reduce((a, b) => peso(b[0], veces) > peso(a[0], veces) ? b : a);
      // Si en la frase hay dos de la misma familia, la que sale antes.
      const { 0: elegida, index } = validas.find(p => familia(p[0]) === familia(mejor[0]));
      // Si ya está en la presentación, no se repite.
      if (!rojas.some(([desde, hasta]) => index >= desde && index < hasta)) rojas.push([index, index + elegida.length]);
    }
    let puesto = 0;
    for (const [desde, hasta] of rojas.sort((a, b) => a[0] - b[0])) {
      const roja = document.createElement("em");
      roja.textContent = frase.slice(desde, hasta);
      trozos.push(frase.slice(puesto, desde), roja);
      puesto = hasta;
    }
    trozos.push(frase.slice(puesto));
  }
  return trozos;
}

const contarPalabras = texto => texto.split(/\s+/).filter(p => /[\p{L}\p{N}]/u.test(p)).length;
const segundosDe = texto => contarPalabras(texto) * 60 / POR_MINUTO;
const reloj = s => `${Math.floor(s / 60)}:${String(Math.floor(s % 60)).padStart(2, "0")}`;

/** A pantalla completa y sin grabar. Cuenta y sube como el móvil. */
class Teleprompter {
  static GRABA = 2 + 1 / 3;    // Cuando el 1 da el destello y arranca el reloj.
  static SIN_CUENTA = 3;       // Cuando se va el 1.
  static AIRE = 2 + 1 / 3 + 1.5; // Cuando empieza a subir el texto.
  static VELOCIDADES = [1, .75, 1.125];

  constructor(guion, velocidad, alCambiar, alSalir) {
    Object.assign(this, { guion, velocidad, alCambiar, alSalir });
    this.fase = "parado";
    this.avance = this.segundos = this.pasado = 0;
    this.palabras = Math.max(1, contarPalabras(guion.texto));
    this.limite = guion.segundos || 60;
    this.caja = document.getElementById("lector");
    this.rollo = document.getElementById("rollo");
    this.teclas = e => {
      if (e.key === " ") { e.preventDefault(); if (!e.repeat) this.pulsar(); }
      if (e.key === "Escape") this.salir();
    };
    this.medir = () => this.colocar();
    this.pantalla = () => { if (!document.fullscreenElement && this.estuvo) this.salir(); };
    addEventListener("keydown", this.teclas);
    addEventListener("resize", this.medir);
    document.addEventListener("fullscreenchange", this.pantalla);
    document.getElementById("marcha").onclick = () => this.pulsar();
    document.getElementById("rapidez").onclick = () => this.cambiar();
    document.getElementById("salir").onclick = () => this.salir();
    this.caja.hidden = false;
    document.activeElement?.blur();
    document.documentElement.requestFullscreen({ navigationUI: "hide" }).then(() => { this.estuvo = true; }, () => {});
    // Mientras se lee, la pantalla no se apaga.
    navigator.wakeLock?.request("screen").then(luz => { this.fuera ? luz.release() : this.luz = luz; }, () => {});
    document.fonts.load("76px Lectura").then(() => this.colocar(), () => this.colocar());
  }

  colocar() {
    if (this.fuera) return;
    const u = Math.min(innerWidth / 1480, innerHeight / 832), letra = 76 * u;
    this.caja.style.setProperty("--u", u + "px");
    const lienzo = document.createElement("canvas").getContext("2d");
    lienzo.font = `${letra}px Lectura`;
    this.lineas = repartir(this.guion.texto, t => lienzo.measureText(t).width, innerWidth - 176 * u);
    this.paso = letra * 1.172 * 1.3;
    this.tope = (this.lineas.length - 1) * this.paso;
    // Las rojas se buscan en el texto entero, porque una frase ocupa varias líneas.
    const texto = document.createElement("div");
    texto.append(...resaltar(this.lineas.join("\n")));
    texto.className = "texto";
    this.rollo.replaceChildren(texto);
    const raya = document.createElement("div");
    raya.className = "raya";
    raya.innerHTML = "<i></i><i></i><i></i>";
    raya.style.top = this.tope + letra * 1.172 + 34 * u + "px";
    this.rollo.append(raya);
    this.pintar();
  }

  /** Líneas que sube cada segundo, para leer 150 palabras por minuto. */
  get ritmo() {
    return this.lineas.length * POR_MINUTO / 60 / this.palabras * Teleprompter.VELOCIDADES[this.velocidad];
  }

  // El avance va en líneas. Al final sube una más, para que dé tiempo a leer la última.
  get final() { return this.lineas.length; }

  cambiar() {
    if (this.fase !== "parado") return;
    this.velocidad = (this.velocidad + 1) % 3;
    this.alCambiar(this.velocidad);
    this.pintar();
  }

  pulsar() {
    if (!this.lineas) return;
    if (this.fase !== "parado") return this.parar();
    const ahora = performance.now() / 1000;
    if (this.avance > 0 && this.avance < this.final) {
      this.fase = "leyendo"; // Estaba parado a medias: sigue por donde iba.
    } else {
      this.avance = this.segundos = this.pasado = 0;
      this.fase = "cuenta";
      this.empezo = ahora;
    }
    if (!this.latido) {
      this.antes = ahora;
      this.latido = requestAnimationFrame(() => this.latir());
    }
    this.pintar();
  }

  /** Para solo el texto: el tiempo sigue corriendo. */
  parar() {
    if (!this.avance) return this.acabar();
    this.fase = "parado";
    this.pintar();
  }

  /** Se para todo: ha llegado al final o no había empezado. */
  acabar() {
    cancelAnimationFrame(this.latido);
    this.latido = 0;
    if (!this.avance) this.segundos = 0;
    this.fase = "parado";
    this.pintar();
  }

  salir() {
    if (this.fuera) return;
    this.fuera = true;
    cancelAnimationFrame(this.latido);
    removeEventListener("keydown", this.teclas);
    removeEventListener("resize", this.medir);
    document.removeEventListener("fullscreenchange", this.pantalla);
    this.luz?.release();
    this.caja.hidden = true;
    if (document.fullscreenElement) document.exitFullscreen().catch(() => {});
    this.alSalir();
  }

  // El movimiento, siempre con el tiempo real.
  latir() {
    const ahora = performance.now() / 1000;
    if (this.fase === "cuenta") {
      this.pasado = ahora - this.empezo;
      this.segundos = Math.max(0, this.pasado - Teleprompter.GRABA);
      if (this.pasado >= Teleprompter.AIRE) this.fase = "leyendo";
    } else {
      this.segundos += ahora - this.antes;
      if (this.fase === "leyendo") this.avance += (ahora - this.antes) * this.ritmo;
      if (this.avance >= this.final) {
        this.avance = this.final;
        return this.acabar();
      }
    }
    this.antes = ahora;
    this.pintar();
    this.latido = requestAnimationFrame(() => this.latir());
  }

  pintar() {
    if (!this.lineas) return;
    this.rollo.style.transform = `translate3d(0, ${-Math.min(this.avance * this.paso, this.tope)}px, 0)`;
    const contando = this.fase === "cuenta" && this.pasado < Teleprompter.SIN_CUENTA;
    const anda = this.fase !== "parado";
    this.caja.className = (contando ? "contando " : "") + (anda ? "anda " : "") + (anda && !contando ? "quieto" : "");

    const cuenta = document.getElementById("cuenta");
    const numero = contando ? String(Math.max(1, 3 - Math.floor(this.pasado))) : "";
    if (cuenta.textContent !== numero) cuenta.textContent = numero;
    // En el 1, un destello rojo y otra vez blanco.
    const destello = this.pasado - Teleprompter.GRABA;
    const rojo = contando && destello >= 0 ? 100 - 100 * Math.min(1, Math.max(0, (destello - .35) / .2)) : 0;
    cuenta.style.color = `color-mix(in srgb, #ff3b30 ${rojo}%, #f5f6f7)`;

    const caja = document.getElementById("reloj"), hora = reloj(this.segundos);
    if (caja.lastElementChild.textContent !== hora) caja.lastElementChild.textContent = hora;
    // Gris hasta que empieza, verde mientras va a tiempo y rojo al llegar al suyo.
    caja.className = !this.segundos ? "" : Math.floor(this.segundos) >= this.limite ? "pasado" : "bien";

    const boton = document.getElementById("rapidez"), cual = ["", "lento", "rapido"][this.velocidad];
    if (boton.className !== cual || !boton.firstChild) {
      boton.className = cual;
      const punta = cual === "rapido" ? "31.8 21.9" : "20.2 21.9";
      boton.innerHTML = !cual ? "1×" : `<svg viewBox="0 0 52 52"><path d="M17.3 32.4a10.5 10.5 0 1 1 17.4 0M26 27.2 ${punta}"/><circle cx="26" cy="27.2" r="2.5" fill="currentColor" stroke="none"/></svg>`;
    }
  }
}
