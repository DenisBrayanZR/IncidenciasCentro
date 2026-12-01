import json
import urllib.error
import urllib.request

BASE_URL = "http://localhost:8080"


def peticion(metodo, ruta, cuerpo=None, token=None):
    url = BASE_URL + ruta
    headers = {"Content-Type": "application/json"}
    if token:
        headers["Authorization"] = f"Bearer {token}"

    data = json.dumps(cuerpo).encode("utf-8") if cuerpo is not None else None
    req = urllib.request.Request(url, data=data, headers=headers, method=metodo)
    try:
        with urllib.request.urlopen(req) as resp:
            contenido = resp.read().decode("utf-8")
            return resp.status, json.loads(contenido) if contenido else None
    except urllib.error.HTTPError as e:
        contenido = e.read().decode("utf-8")
        try:
            return e.code, json.loads(contenido) if contenido else None
        except json.JSONDecodeError:
            return e.code, {"error": contenido}


def comprobar(nombre, esperado, obtenido, detalle=None):
    ok = "OK" if esperado == obtenido else "FALLO"
    print(f"[{ok}] {nombre} -> esperado {esperado}, obtenido {obtenido} ({detalle})")
    assert esperado == obtenido, f"Error en: {nombre}"


def main():
    print("=== Comprobando API de Incidencias del Centro ===")

    # 1. Sin token y token inválido -> 401
    st, body = peticion("GET", "/incidencias")
    comprobar("GET /incidencias sin token", 401, st, body)

    st, body = peticion("GET", "/incidencias", token="token.falso.123")
    comprobar("GET /incidencias con token inválido", 401, st, body)

    # 2. Registro de dos usuarios básicos (puede devolver 201 o 409 si ya existen)
    for nombre, email in [("Ana", "ana@centro.es"), ("Luis", "luis@centro.es")]:
        st, body = peticion("POST", "/auth/register", {
            "nombre": nombre,
            "email": email,
            "password": "password123"
        })
        if st == 201:
            comprobar(f"Registro {email} con ROLE_USER", "ROLE_USER", body["rol"], body)
        else:
            print(f"[INFO] {email} ya estaba registrado (HTTP {st})")

    # 3. Login Ana y Luis
    st, ana_login = peticion("POST", "/auth/login", {"email": "ana@centro.es", "password": "password123"})
    comprobar("Login Ana", 200, st)
    token_ana = ana_login["token"]

    st, luis_login = peticion("POST", "/auth/login", {"email": "luis@centro.es", "password": "password123"})
    comprobar("Login Luis", 200, st)
    token_luis = luis_login["token"]

    # 4. Ana y Luis crean incidencias
    st, inc_ana = peticion("POST", "/incidencias", {
        "titulo": "Proyector aula 101",
        "descripcion": "No enciende la lámpara"
    }, token=token_ana)
    comprobar("Ana crea incidencia", 201, st, inc_ana)

    st, inc_luis = peticion("POST", "/incidencias", {
        "titulo": "PC aula 204",
        "descripcion": "Sin conexión a red"
    }, token=token_luis)
    comprobar("Luis crea incidencia", 201, st, inc_luis)

    # 5. Ana solo ve sus incidencias y NO puede ver la de Luis por URL -> 403
    st, lista_ana = peticion("GET", "/incidencias", token=token_ana)
    comprobar("Ana lista incidencias", 200, st)
    assert all(i["autorEmail"] == "ana@centro.es" for i in lista_ana), "Ana vio incidencias ajenas!"
    print(f"[OK] Ana solo ve sus propias incidencias ({len(lista_ana)})")

    st, body = peticion("GET", f"/incidencias/{inc_luis['id']}", token=token_ana)
    comprobar(f"Ana intenta GET /incidencias/{inc_luis['id']} de Luis", 403, st, body)

    # 6. Ana (USER) no puede cambiar estado ni ver usuarios -> 403
    st, body = peticion("PATCH", f"/incidencias/{inc_ana['id']}/estado", {"estado": "EN_PROCESO"}, token=token_ana)
    comprobar("Ana intenta cambiar estado", 403, st, body)

    st, body = peticion("GET", "/usuarios", token=token_ana)
    comprobar("Ana intenta GET /usuarios", 403, st, body)

    print("\nTodas las comprobaciones básicas han pasado correctamente.")


if __name__ == "__main__":
    main()
