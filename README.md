<div align="center">

# NeblixVPN

### *VPN gratuita con Tor: oculta tu IP y cifra tu tráfico, sin cuenta y sin suscripción*

</div>

NeblixVPN es una VPN gratuita para Android basada en Tor: cifra tu tráfico y
oculta tu IP haciéndolo pasar por la red Tor. Sin cuenta y sin suscripción.
Interfaz sencilla en español, con conexión de un toque, elección de país de
salida, selección de apps protegidas y puentes para redes que bloquean la
conexión.

## Crédito y licencia

NeblixVPN es un fork de código abierto de
[Orbot](https://github.com/guardianproject/orbot-android), creado por
Nathan Freitas / The Guardian Project. Todo el crédito del motor Tor y de la
app original es de sus autores. Este fork cambia la marca y la interfaz; no es
un producto oficial de Tor ni de The Guardian Project.

Licencia BSD de 3 cláusulas, igual que el proyecto original. El archivo
`LICENSE` y los avisos de copyright originales se mantienen intactos.

### Build Instructions

#### Obtaining `hev-socks5-tunnel` Native Code Dependency

Orbot is built with [hev-socks5-tunnel](https://github.com/heiher/hev-socks5-tunnel). Before you can build Orbot, you'll need to clone the submodule
for this dependency. Once cloned, Android Studio + Gradle will take care of building the C code.

```bash
git clone --recursive https://github.com/bsolutionrd/NeblixVPN
# you should be good to go building NeblixVPN
cd NeblixVPN 
# build a debug APK of NeblixVPN
./gradlew assembleFullpermFossDebug
```

Or, if you already cloned the repo:

```bash
cd NeblixVPN
git pull
git submodule update --init --recursive
# build a debug APK of NeblixVPN 
./gradlew assembleFullpermFossDebug
```

If, sometime later, you pull new commits to Orbot an and see that there are changes to `app/src/main/jni/hev-socks5-tunnel` that means that the `hev-socks5-tunnel` version we use in Orbot has been updated. You will have to update to the new version of `hev-socks5-tunnel` by running:

```bash
# update to the new version of hev-socks5-tunnel Orbot uses
git submodule update --init --recursive

# you should no longer see that there are changes to hev-socks5-tunnel in git...
git status 
```

### Build Flavors

Orbot has two flavor dimensions. `fullperm` / `nightly` selects the app ID, and `play` / `foss` selects the store:

- `foss`: no proprietary dependencies. Use this for F-Droid and other non-Play builds. The tip jar is hidden.
- `play`: includes the Google Play Billing library for the tip jar (in-app tips). Use this for Google Play releases, e.g. `./gradlew assembleFullpermPlayRelease`.

### Unit Tests 

Orbot has unit tests for bridge parsing, please add new tests when introducing new features and tests to ensure old features work correctly are kindly welcomed.

To run the test suite:

```bash
./gradlew :app:testFullpermFossDebugUnitTest
```

### Viewing Logs 

Recently `tor` was added to be its own Linux process on Android instead of having it run within the primary app process. That means that you will no longer see logs from `tor`, `OrbotService`, `OrbotVPNManager`, etc. within Android Studio. In order to see these logs you can use:


`adb logcat  --pid=$(adb shell pidof -s "org.torproject.android.debug") -v color` to see the app logs in your terminal

`adb logcat  --pid=$(adb shell pidof -s "org.torproject.android.debug:tor") -v color` and to see the `tor` process logs.

**There is a helper script to get both of these logs printed side-by-side with `tmux`. From the root directory run:

```bash
./scripts/view_logs_tmux.sh
```

You may need to initially do some configuration to obtain `tmux` and add `adb` to your `PATH`:

```bash
# on Mac OS 
brew install tmux 


# on debian + friends:
sudo apt intstall tmux 

# then make sure adb is in your path in your .bashrc or similar file:
export ANDROID_HOME=~/Android/Sdk
export PATH=$PATH:$ANDROID_HOME/platform-tools


# on mac you do the above or you can get a copy of adb via homebrew...
brew install android-platform-tools
```

### Checking for Android updates 
```bash
./gradlew versionCatalogUpdate --check
```

**Copyright &#169; 2009-2026, Nathan Freitas, The Guardian Project**
