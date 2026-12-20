# Fallen Empire

Juego de navegador por partidas. Aplicación independiente de la web MicroGames:
comparte la base de datos y recibe a los usuarios mediante un token de un solo uso.

## Estructura
- `config/`      Seguridad, scheduler, datos iniciales (tipos de partida).
- `security/`    Canje del token de acceso (`/sso`) y sesión propia del juego.
- `player/`      Copia mínima del usuario (`fe_player`).
- `game/`        Partidas, tipos de partida, jugadores por partida y reloj de juego.
- `controllers/` Pantallas: inicio, lista de partidas, crear partida.

## Puesta en marcha local
1. Copia `mvnw`, `mvnw.cmd` y `.mvn/` de la web si no se copiaron (ver comprobación al final).
2. Crea `.env` en esta carpeta (está en .gitignore):
   ```
   DB_HOST=localhost
   DB_PORT=3306
   DB_NAME=mg_website
   DB_USERNAME=...
   DB_PASSWORD=...
   WEB_URL=http://localhost:8090
   ```
3. Arranca primero la web (crea la tabla `login_token`) y luego el juego (puerto 8091, ruta `/game`; en Tomcat, 8081).
4. Entra en la web, inicia sesión y pulsa "Jugar Fallen Empire".

## Producción (Tomcat)
- `mvnw package` genera `target/game.war`. Cópialo a `webapps/` junto al `ROOT.war` de la web.
- Variable `WEB_URL` = URL pública de la web. En la web, `GAME_URL` = URL pública del juego (`.../game`).

## Reglas de la base de datos compartida
- Este proyecto solo mapea tablas `fe_*`. No incluyas entidades de la web.
- `login_token` es de la web: aquí solo se lee y se marca como usada (SQL directo en `SsoService`).
- Si creas un usuario de BD propio para el juego: todos los permisos sobre `fe_*` y
  SELECT/UPDATE sobre `login_token`.
