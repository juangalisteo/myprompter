// La interfaz común de los programas de My: el nombre, la portada, el engranaje y los ajustes.
// Se cambia solo en MYPROGRAM/00_CONFIG/13_INTERFACE; 01_ACTUALIZAR_INTERFACES.cmd la copia a cada programa.
// <script src="my/names.js"></script><script src="my/my.js" data-program="MyReels"></script>
(() => {
  const NAME = document.currentScript.dataset.program, MARK = window.MY_NAMES[NAME], ROOT = document.documentElement;
  const YEAR = "2027", AUTHOR = "Juan Galisteo", OWN = "negro", HEX = /^#[0-9a-f]{6}$/;
  // Negro es la marca del programa; los demás son iguales en todos.
  const COLOURS = [["Negro", OWN], ["Rojo", "#ff5a5f"], ["Naranja", "#ff9a45"], ["Amarillo", "#ffd93d"], ["Verde", "#4fd17f"], ["Azul", "#4aa8ff"], ["Morado", "#a26bff"], ["Blanco", "#ffffff"]];
  const M = "M25 69V43a12.5 12.5 0 0 1 25 0V69M50 43a12.5 12.5 0 0 1 25 0V46.5";
  const key = (what) => `${NAME.toLowerCase()}-${what}`;
  const read = (what, usual) => { try { return localStorage.getItem(key(what)) ?? usual; } catch { return usual; } };
  const keep = (what, value) => { try { localStorage.setItem(key(what), value); } catch { /* la próxima vez sale como de serie */ } };
  let count = 0;

  const fade = (id, from, to) => `<linearGradient id="${id}" gradientUnits="userSpaceOnUse" x1="${from}" y1="0" x2="${to}" y2="0">${MARK.stops.map((c, n) => `<stop offset="${n / (MARK.stops.length - 1)}" stop-color="${c}"/>`).join("")}</linearGradient>`;
  function drawing() {
    const id = `my${++count}`;
    return `<defs>${fade(`${id}w`, MARK.start, MARK.end)}${fade(`${id}p`, 66.4, 83.6)}</defs><path d="${M}" fill="none" stroke="#fff" stroke-width="13.5" stroke-linecap="round" stroke-linejoin="round"/><circle cx="75" cy="68" r="8.6" fill="url(#${id}p)"/><path d="${MARK.y}" fill="#fff"/><path d="${MARK.word}" fill="url(#${id}w)"/>`;
  }
  /** El nombre, del alto que se pida. */
  function mark(high) {
    const wide = MARK.end - 16.25;
    return `<svg class="my-mark" role="img" aria-label="${NAME}" style="width:${((high * wide) / 75).toFixed(1)}px;height:${high}px" viewBox="17.25 22 ${wide.toFixed(2)} 75">${drawing()}</svg>`;
  }
  /** El nombre de la portada: acaba donde empiezan las tarjetas y, detrás, va grande y solo con la línea, con el centro de su «m» justo en el de la «m» del nombre. */
  function name() {
    const middle = 447 + 0.94 * (50 - MARK.end);
    const big = Math.max(2.2, Math.min(3.2, (middle + 34) / 31.75)); // en los nombres largos, algo menor: que no toque el título
    return `<svg class="my-name" aria-hidden="true" width="860" height="188" viewBox="0 0 860 188"><path class="my-line" d="${MARK.line}" transform="translate(${middle.toFixed(2)} 96.56) scale(${big.toFixed(3)}) translate(-50 -49.75)" vector-effect="non-scaling-stroke"/><g class="my-solid" transform="translate(447 121) scale(.94) translate(${-MARK.end} -75.75)">${drawing()}</g></svg>`;
  }

  const clean = (colour) => (HEX.test(colour) ? colour : OWN);
  let ground = clean(read("fondo", OWN)), version = "", author = AUTHOR, rows = [], box;
  function paint() {
    const own = ground === OWN;
    ROOT.dataset.my = own ? "own" : "colour";
    ROOT.dataset.myProgram = NAME;
    ROOT.dataset.myColour = ground;
    ROOT.style.setProperty("--my-tint", own ? MARK.colour : ground);
    if (!box) return;
    for (const one of box.querySelectorAll("[data-one]")) one.setAttribute("aria-checked", one.dataset.one === ground);
    const other = box.querySelector("label"), spare = !COLOURS.some((c) => c[1] === ground);
    other.toggleAttribute("data-on", spare);
    other.style.setProperty("--one", spare ? ground : "transparent");
    other.firstElementChild.value = own ? MARK.colour.toLowerCase() : ground;
  }
  function pick(colour) {
    ground = clean(colour);
    keep("fondo", ground);
    paint();
  }

  const icon = (d) => `<svg viewBox="0 0 24 24" aria-hidden="true"><path d="${d}"/></svg>`;
  const CLOSE = icon("M6 6l12 12M18 6 6 18");
  const GEAR = icon("M9.7 4.1a2.3 2.3 0 0 1 4.6 0 2.3 2.3 0 0 0 3.3 1.9 2.3 2.3 0 0 1 2.3 4 2.3 2.3 0 0 0 0 3.9 2.3 2.3 0 0 1-2.3 4 2.3 2.3 0 0 0-3.3 1.9 2.3 2.3 0 0 1-4.6 0 2.3 2.3 0 0 0-3.3-1.9 2.3 2.3 0 0 1-2.3-4 2.3 2.3 0 0 0 0-3.9 2.3 2.3 0 0 1 2.3-4 2.3 2.3 0 0 0 3.3-1.9M15 12a3 3 0 1 1-6 0 3 3 0 0 1 6 0");
  const DROP = icon("m12 9-8.4 8.4A2 2 0 0 0 3 18.8V20a1 1 0 0 1-.3.7L2 21.4a.35.35 0 0 0 .6.6l.7-.7A1 1 0 0 1 4 21h1.2a2 2 0 0 0 1.4-.6L15 12M18 9l.4.4a1 1 0 1 1-3 3l-3.8-3.8a1 1 0 1 1 3-3l.4.4 3.4-3.4a1 1 0 1 1 3 3z");

  function settings() {
    box = document.createElement("dialog");
    box.className = "my-settings";
    box.setAttribute("aria-label", "Ajustes");
    box.innerHTML = `<div class="my-card my-cover">${mark(58)}<button type="button" title="Cerrar" aria-label="Cerrar">${CLOSE}</button></div>
      <div class="my-rows"><div><span>Color</span><div class="my-colours" role="radiogroup" aria-label="Color">${COLOURS.map(([text, value]) => `<button type="button" role="radio" data-one="${value}" title="${text}" aria-label="${text}" style="--one:${value === OWN ? "#000" : value}"><i></i></button>`).join("")}<label title="Otro color"><input type="color" aria-label="Otro color"><i>${DROP}</i></label></div></div></div>
      <footer><span>© ${YEAR} ${author}</span><span>Versión <b></b></span></footer>`;
    for (const row of rows) {
      const line = document.createElement("div"), text = document.createElement("span"), button = document.createElement("button");
      text.textContent = row.text;
      button.type = "button";
      button.className = "my-switch";
      button.append(document.createElement("i"));
      button.setAttribute("role", "switch");
      button.setAttribute("aria-label", row.text);
      button.setAttribute("aria-checked", on(row.key));
      button.onclick = () => {
        keep(row.key, on(row.key) ? "no" : "si");
        button.setAttribute("aria-checked", on(row.key));
        dispatchEvent(new Event("my-change"));
      };
      line.append(text, button);
      box.querySelector(".my-rows").append(line);
    }
    box.querySelector("footer b").textContent = version;
    box.onclick = (event) => {
      const one = event.target.closest("[data-one]");
      if (one) pick(one.dataset.one);
      else if (event.target === box || event.target.closest(".my-cover button")) box.close();
    };
    box.querySelector("input").oninput = (event) => pick(event.target.value);
    document.body.append(box);
    paint();
  }
  /** Si está puesto uno de los ajustes propios del programa. */
  const on = (what) => read(what, "si") !== "no";

  /** Pone el engranaje. ``own``: los ajustes propios del programa, [{ key, text }], que se encienden y se apagan.
      ``authors``: solo si el programa es de más de uno. */
  function start({ version: number, own = [], authors = AUTHOR }) {
    version = number;
    author = authors;
    rows = own;
    const gear = document.createElement("button");
    gear.type = "button";
    gear.className = "my-gear";
    gear.title = "Ajustes";
    gear.setAttribute("aria-label", "Ajustes");
    gear.innerHTML = GEAR;
    gear.onclick = () => {
      if (!box) settings();
      box.showModal();
    };
    document.body.append(gear);
  }

  paint();
  window.My = { mark, name, on, start };
})();
