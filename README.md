<p align="center">
  <img src="assets/neblixvpn-logo.svg" width="160" alt="Logo de NeblixVPN">
</p>

<h1 align="center">NeblixVPN</h1>

<p align="center"><strong>VPN gratuita con Tor: oculta tu IP y cifra tu tráfico, sin cuenta y sin suscripción</strong></p>

<p align="center">
  <a href="https://github.com/bsolutionrd/NeblixVPN/releases/latest"><img src="https://img.shields.io/github/v/release/bsolutionrd/NeblixVPN?label=%C3%BAltima%20versi%C3%B3n&color=2DD4BF" alt="Última versión"></a>
  <a href="https://github.com/bsolutionrd/NeblixVPN/releases"><img src="https://img.shields.io/github/downloads/bsolutionrd/NeblixVPN/total?label=descargas&color=2DD4BF" alt="Descargas totales"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/licencia-BSD--3--Clause-2DD4BF" alt="Licencia BSD-3-Clause"></a>
  <img src="https://img.shields.io/badge/plataforma-Android-2DD4BF" alt="Plataforma Android">
  <a href="https://github.com/bsolutionrd/NeblixVPN/actions/workflows/android.yml"><img src="https://img.shields.io/github/actions/workflow/status/bsolutionrd/NeblixVPN/android.yml?branch=master&label=compilaci%C3%B3n&color=2DD4BF" alt="Estado de compilación"></a>
</p>

NeblixVPN protege tu conexión en Android con un solo toque: cifra tu tráfico y lo pasa por la red Tor para que las páginas y apps que usas no vean tu IP real. Sin cuenta, sin suscripción y sin servidores propios que registrar lo que haces.

## Descarga

**[Descargar la última versión (APK)](https://github.com/bsolutionrd/NeblixVPN/releases/latest)**

1. Abre el enlace y descarga el archivo `.apk` de la última versión.
2. Ábrelo en tu teléfono Android e instálalo (Android puede pedirte permiso para instalar desde tu navegador).
3. Abre NeblixVPN, toca el botón grande y listo: estás protegido.

## Vista previa

<p align="center">
  <img src="assets/pantalla-conexion.svg" width="170" alt="Pantalla Conexión de NeblixVPN">
  <img src="assets/pantalla-apps.svg" width="170" alt="Pantalla Apps de NeblixVPN">
  <img src="assets/pantalla-puentes.svg" width="170" alt="Pantalla Puentes de NeblixVPN">
  <img src="assets/pantalla-registro.svg" width="170" alt="Pantalla Registro de NeblixVPN">
  <img src="assets/pantalla-ajustes.svg" width="170" alt="Pantalla Ajustes de NeblixVPN">
</p>

## Funciones

- **Un toque para conectar**: botón grande, estado claro (Desconectado, Conectando..., Conectado) y tu IP y país de salida a la vista.
- **Cambiar ubicación**: elige el país de salida o deja «Automático (mejor ruta)», conectado o desconectado.
- **Apps protegidas**: protege todo el teléfono o solo las apps que elijas, con buscador y contador.
- **Puentes**: si tu red bloquea la conexión, usa puentes (Automático, Snowflake, obfs4 o personalizado) para entrar igual.
- **Bloqueo de anuncios**: quita anuncios y rastreadores en apps, juegos y navegador con una lista local en tu teléfono (nadie ve tus consultas), contador de bloqueados hoy y opción de permitir un dominio si una app se rompe. Se puede apagar en Ajustes.
- **Actualización dentro de la app**: cuando salga una versión nueva te llega una notificación fuera de la app y un aviso dentro; al tocarla se descarga e instala dentro de NeblixVPN, sin abrir el navegador (Android siempre pide confirmar la instalación). Se puede apagar en Ajustes («Avisarme de actualizaciones»).
- **Notificación permanente opcional**: en Ajustes, «Mostrar notificación» la enciende o apaga. Apagada no sale desconectado; conectado Android obliga a una mínima y silenciosa.
- **Nueva identidad y verificar mi IP**: cambia tu ruta e IP sin desconectar, y comprueba la IP que ven las páginas.
- **Velocidad y tiempo**: bajada, subida y tiempo conectado en Conexión y en la notificación, con acciones para conectar, desconectar y nueva identidad.
- **Widget**: conecta y desconecta desde la pantalla de inicio.
- **Wifi público**: opción para conectarse solo en redes wifi abiertas y desconectarse al salir.
- **País favorito y recientes**: arriba en Cambiar ubicación.
- **Bloqueo fuerte opcional e historial**: lista extra más agresiva que se descarga solo si la activas (puede romper algunas páginas) y dominios bloqueados hoy, solo en tu teléfono.
- **Copia de ajustes**: exporta e importa tu configuración en un archivo, sin secretos.
- **Registro en vivo**: mira lo que hace la app, con filtros, copiar y limpiar.
- **Ajustes simples**: VPN de todo el teléfono, modo proxy local (SOCKS) y conectar al iniciar el teléfono.
- **En español y sin tecnicismos**: pensado para quien no sabe qué es Tor y no necesita saberlo.
- **Sin cuenta y sin suscripción**: gratis, de código abierto y sin rastreo.

## ¿Cómo funciona?

Al conectar, NeblixVPN crea un túnel cifrado en tu teléfono y manda tu tráfico por la red Tor, una red mundial de relevos voluntarios. Tu tráfico salta por varios relevos antes de llegar a internet, así que la página que visitas ve la IP del último relevo, no la tuya, y tu proveedor de internet no ve qué páginas visitas.

No hay servidores de NeblixVPN: la red es de voluntarios, por eso no hace falta cuenta ni pago.

## Límites honestos

- **Es más lento que un VPN comercial**: tu tráfico da varias vueltas por el mundo. Sirve para privacidad, no para velocidad.
- **El país de salida depende de los nodos disponibles**: puedes pedir un país, pero no es como elegir servidor en un VPN de pago; si no hay salida en ese país, la conexión puede tardar o fallar.
- **No quita los anuncios de video de YouTube**: salen del mismo dominio que los videos, así que ningún bloqueador por dominio puede quitarlos sin romper YouTube. Tampoco quita publicaciones patrocinadas dentro de redes sociales.
- **No desbloquea streaming**: Netflix y similares bloquean las salidas de Tor; NeblixVPN no sirve para ver catálogos de otros países.
- **Un solo VPN activo en Android**: si usas otro VPN o bloqueador con VPN local, tienes que apagarlo para usar NeblixVPN, y viceversa.

## Compilar desde el código

Requisitos: Java 24, Android SDK 37.0 y NDK 30.

```bash
git clone --recursive https://github.com/bsolutionrd/NeblixVPN.git
cd NeblixVPN
./gradlew assembleFullpermFossDebug
```

El APK queda en `app/build/outputs/apk/fullpermFoss/debug/`. La variante `foss` no incluye dependencias propietarias.

## Licencia y crédito

NeblixVPN es un fork de código abierto de [Orbot](https://github.com/guardianproject/orbot-android), la app de The Guardian Project que lleva Tor a Android, distribuido bajo la licencia BSD de 3 cláusulas (ver [LICENSE](LICENSE)). El motor de Tor y el trabajo original son de Nathan Freitas, The Guardian Project y The Tor Project; el rediseño, la marca NeblixVPN y los textos en español son de Black Solution. La lista de bloqueo de anuncios está basada en [StevenBlack/hosts](https://github.com/StevenBlack/hosts) (licencia MIT, Copyright © Steven Black) y se actualiza cada semana.

NeblixVPN **no** es un producto oficial de The Guardian Project ni de The Tor Project, y no está respaldado por ellos.

---

<p align="center">NeblixVPN · Black Solution</p>
