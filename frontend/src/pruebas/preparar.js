// Las pruebas corren en Node, que no tiene localStorage ni sessionStorage como el navegador.
// Les doy una versión simple en memoria para que apiLocal.js funcione igual que en la página.
class AlmacenEnMemoria {
  constructor() { this.datos = new Map() }
  getItem(clave) { return this.datos.has(clave) ? this.datos.get(clave) : null }
  setItem(clave, valor) { this.datos.set(clave, String(valor)) }
  removeItem(clave) { this.datos.delete(clave) }
  clear() { this.datos.clear() }
}

globalThis.localStorage = new AlmacenEnMemoria()
globalThis.sessionStorage = new AlmacenEnMemoria()

// apiLocal arma los enlaces de activación con la dirección de la página
globalThis.window ??= { location: new URL('http://localhost/plataforma-concursos/') }
