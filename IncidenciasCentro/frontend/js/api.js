async function peticion(ruta, opciones = {}) {
  const token = localStorage.getItem("jwt_token");
  const headers = {
    "Content-Type": "application/json",
    ...(token ? { Authorization: `Bearer ${token}` } : {}),
    ...opciones.headers,
  };

  const respuesta = await fetch(API_URL + ruta, {
    ...opciones,
    headers,
  });

  if (respuesta.status === 204) {
    return null;
  }

  const texto = await respuesta.text();
  let datos = null;
  try {
    datos = texto ? JSON.parse(texto) : null;
  } catch {
    datos = { error: texto };
  }

  if (!respuesta.ok) {
    const mensaje =
      (datos && (datos.error || Object.values(datos).join(", "))) ||
      `Error ${respuesta.status}`;
    const error = new Error(`${respuesta.status}: ${mensaje}`);
    error.status = respuesta.status;
    throw error;
  }

  return datos;
}

const enviar = (metodo, ruta, cuerpo) =>
  peticion(ruta, { method: metodo, body: JSON.stringify(cuerpo) });

const api = {
  auth: {
    register: (datos) => enviar("POST", "/auth/register", datos),
    login: (datos) => enviar("POST", "/auth/login", datos),
  },
  incidencias: {
    listar: () => peticion("/incidencias"),
    obtener: (id) => peticion(`/incidencias/${id}`),
    crear: (datos) => enviar("POST", "/incidencias", datos),
    cambiarEstado: (id, estado) =>
      enviar("PATCH", `/incidencias/${id}/estado`, { estado }),
    eliminar: (id) => peticion(`/incidencias/${id}`, { method: "DELETE" }),
  },
  usuarios: {
    listar: () => peticion("/usuarios"),
    cambiarRol: (id, rol) => enviar("PATCH", `/usuarios/${id}/rol`, { rol }),
  },
};
