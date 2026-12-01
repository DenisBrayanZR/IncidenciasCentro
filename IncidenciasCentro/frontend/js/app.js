const msgEl = document.getElementById("mensaje");
const seccionAuth = document.getElementById("seccion-auth");
const seccionApp = document.getElementById("seccion-app");
const seccionAdmin = document.getElementById("seccion-admin");
const usuarioInfo = document.getElementById("usuario-info");
const usuarioNombreEl = document.getElementById("usuario-nombre");
const usuarioRolEl = document.getElementById("usuario-rol");
const tablaIncidencias = document.getElementById("tabla-incidencias");
const tablaUsuarios = document.getElementById("tabla-usuarios");
const detalleIncidenciaEl = document.getElementById("detalle-incidencia");

function mostrarMensaje(texto, tipo = "ok") {
  msgEl.textContent = texto;
  msgEl.className = `mensaje ${tipo}`;
}

function limpiarMensaje() {
  msgEl.className = "mensaje oculto";
  msgEl.textContent = "";
}

function obtenerUsuarioGuardado() {
  const token = localStorage.getItem("jwt_token");
  const raw = localStorage.getItem("usuario_actual");
  if (!token || !raw) return null;
  try {
    return JSON.parse(raw);
  } catch {
    return null;
  }
}

function actualizarVista() {
  const usuario = obtenerUsuarioGuardado();
  detalleIncidenciaEl.classList.add("oculto");

  if (!usuario) {
    seccionAuth.classList.remove("oculto");
    seccionApp.classList.add("oculto");
    usuarioInfo.classList.add("oculto");
    seccionAdmin.classList.add("oculto");
    return;
  }

  seccionAuth.classList.add("oculto");
  seccionApp.classList.remove("oculto");
  usuarioInfo.classList.remove("oculto");

  usuarioNombreEl.textContent = `${usuario.nombre} (${usuario.email})`;
  usuarioRolEl.textContent = usuario.rol;

  document.getElementById("titulo-incidencias").textContent =
    usuario.rol === "ROLE_USER" ? "Mis incidencias" : "Todas las incidencias";

  cargarIncidencias();

  if (usuario.rol === "ROLE_ADMIN") {
    seccionAdmin.classList.remove("oculto");
    cargarUsuarios();
  } else {
    seccionAdmin.classList.add("oculto");
  }
}

async function cargarIncidencias() {
  const usuario = obtenerUsuarioGuardado();
  if (!usuario) return;

  try {
    const lista = await api.incidencias.listar();
    tablaIncidencias.innerHTML = "";

    if (lista.length === 0) {
      tablaIncidencias.innerHTML =
        '<tr><td colspan="7">No hay incidencias registradas.</td></tr>';
      return;
    }

    const puedeCambiarEstado =
      usuario.rol === "ROLE_TECNICO" || usuario.rol === "ROLE_ADMIN";
    const puedeEliminar = usuario.rol === "ROLE_ADMIN";

    lista.forEach((inc) => {
      const tr = document.createElement("tr");
      const fecha = inc.fechaCreacion
        ? new Date(inc.fechaCreacion).toLocaleString("es-ES")
        : "";

      tr.innerHTML = `
        <td>${inc.id}</td>
        <td>${escapeHtml(inc.titulo)}</td>
        <td>${escapeHtml(inc.descripcion)}</td>
        <td>${escapeHtml(inc.autorNombre)}</td>
        <td>${fecha}</td>
        <td><span class="estado ${inc.estado}">${inc.estado}</span></td>
        <td class="acciones-celda"></td>
      `;

      const celdaAcciones = tr.querySelector(".acciones-celda");

      if (puedeCambiarEstado) {
        const select = document.createElement("select");
        ["ABIERTA", "EN_PROCESO", "RESUELTA"].forEach((est) => {
          const opt = document.createElement("option");
          opt.value = est;
          opt.textContent = est;
          if (est === inc.estado) opt.selected = true;
          select.appendChild(opt);
        });
        select.addEventListener("change", async () => {
          try {
            await api.incidencias.cambiarEstado(inc.id, select.value);
            mostrarMensaje(`Incidencia #${inc.id} actualizada a ${select.value}`);
            cargarIncidencias();
          } catch (err) {
            mostrarMensaje(err.message, "error");
          }
        });
        celdaAcciones.appendChild(select);
      }

      if (puedeEliminar) {
        const btnDel = document.createElement("button");
        btnDel.textContent = "Eliminar";
        btnDel.className = "peligro";
        btnDel.style.marginLeft = "0.4rem";
        btnDel.addEventListener("click", async () => {
          try {
            await api.incidencias.eliminar(inc.id);
            mostrarMensaje(`Incidencia #${inc.id} eliminada`);
            cargarIncidencias();
          } catch (err) {
            mostrarMensaje(err.message, "error");
          }
        });
        celdaAcciones.appendChild(btnDel);
      }

      if (!puedeCambiarEstado && !puedeEliminar) {
        celdaAcciones.textContent = "—";
      }

      tablaIncidencias.appendChild(tr);
    });
  } catch (err) {
    mostrarMensaje(err.message, "error");
  }
}

async function cargarUsuarios() {
  try {
    const usuarios = await api.usuarios.listar();
    tablaUsuarios.innerHTML = "";

    usuarios.forEach((u) => {
      const tr = document.createElement("tr");
      tr.innerHTML = `
        <td>${u.id}</td>
        <td>${escapeHtml(u.nombre)}</td>
        <td>${escapeHtml(u.email)}</td>
        <td>${u.rol}</td>
        <td class="rol-celda"></td>
      `;

      const select = document.createElement("select");
      ["ROLE_USER", "ROLE_TECNICO", "ROLE_ADMIN"].forEach((rol) => {
        const opt = document.createElement("option");
        opt.value = rol;
        opt.textContent = rol;
        if (rol === u.rol) opt.selected = true;
        select.appendChild(opt);
      });

      select.addEventListener("change", async () => {
        try {
          await api.usuarios.cambiarRol(u.id, select.value);
          mostrarMensaje(`Rol de ${u.email} cambiado a ${select.value}`);
          cargarUsuarios();
        } catch (err) {
          mostrarMensaje(err.message, "error");
        }
      });

      tr.querySelector(".rol-celda").appendChild(select);
      tablaUsuarios.appendChild(tr);
    });
  } catch (err) {
    mostrarMensaje(err.message, "error");
  }
}

function escapeHtml(texto) {
  const div = document.createElement("div");
  div.textContent = texto ?? "";
  return div.innerHTML;
}

document.getElementById("form-register").addEventListener("submit", async (e) => {
  e.preventDefault();
  const f = e.target;
  try {
    await api.auth.register({
      nombre: f.nombre.value.trim(),
      email: f.email.value.trim(),
      password: f.password.value,
    });
    f.reset();
    mostrarMensaje("Usuario registrado con ROLE_USER. Ya puedes iniciar sesión.");
  } catch (err) {
    mostrarMensaje(err.message, "error");
  }
});

document.getElementById("form-login").addEventListener("submit", async (e) => {
  e.preventDefault();
  const f = e.target;
  try {
    const res = await api.auth.login({
      email: f.email.value.trim(),
      password: f.password.value,
    });
    localStorage.setItem("jwt_token", res.token);
    localStorage.setItem(
      "usuario_actual",
      JSON.stringify({
        id: res.id,
        email: res.email,
        nombre: res.nombre,
        rol: res.rol,
      })
    );
    f.reset();
    limpiarMensaje();
    actualizarVista();
  } catch (err) {
    mostrarMensaje(err.message, "error");
  }
});

document.getElementById("btn-logout").addEventListener("click", () => {
  localStorage.removeItem("jwt_token");
  localStorage.removeItem("usuario_actual");
  limpiarMensaje();
  actualizarVista();
});

document.getElementById("form-incidencia").addEventListener("submit", async (e) => {
  e.preventDefault();
  const f = e.target;
  try {
    await api.incidencias.crear({
      titulo: f.titulo.value.trim(),
      descripcion: f.descripcion.value.trim(),
    });
    f.reset();
    mostrarMensaje("Incidencia creada correctamente");
    cargarIncidencias();
  } catch (err) {
    mostrarMensaje(err.message, "error");
  }
});

document.getElementById("form-buscar-id").addEventListener("submit", async (e) => {
  e.preventDefault();
  const id = e.target.id.value;
  try {
    const inc = await api.incidencias.obtener(id);
    detalleIncidenciaEl.classList.remove("oculto");
    detalleIncidenciaEl.innerHTML = `
      <strong>#${inc.id} - ${escapeHtml(inc.titulo)}</strong> (${inc.estado})<br>
      ${escapeHtml(inc.descripcion)}<br>
      <small>Autor: ${escapeHtml(inc.autorNombre)} (${escapeHtml(inc.autorEmail)})</small>
    `;
    limpiarMensaje();
  } catch (err) {
    detalleIncidenciaEl.classList.add("oculto");
    mostrarMensaje(err.message, "error");
  }
});

document.getElementById("btn-recargar-incidencias").addEventListener("click", cargarIncidencias);
document.getElementById("btn-recargar-usuarios").addEventListener("click", cargarUsuarios);

actualizarVista();
