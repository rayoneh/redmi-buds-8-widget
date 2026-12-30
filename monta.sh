#!/bin/bash
# Monta o APK com os pacotes livres do Ubuntu 24.04:
#   openjdk-21-jdk-headless aapt apksigner zipalign dalvik-exchange libandroid-23-java android-framework-res
# Uso: SENHA='uma senha sua' ./monta.sh
# Na primeira vez cria uma chave de assinatura em chave/minha.jks (ou no caminho de CHAVE).
# Nunca publique a chave nem a senha: as duas ficam fora do git pelo .gitignore.
set -euo pipefail
cd "$(dirname "$0")"
: "${SENHA:?Defina SENHA com a senha da sua chave de assinatura}"
export SENHA
CHAVE=${CHAVE:-chave/minha.jks}
APELIDO=${APELIDO:-widget}
RES=/usr/share/android-framework-res/framework-res.apk
API=/usr/share/java/com.android.android-23.jar
rm -rf saida && mkdir -p saida/gen saida/classes
aapt package -f -m -J saida/gen -M AndroidManifest.xml -S res -I "$RES" -F saida/base.apk -0 arsc
javac -nowarn -Xlint:-options -source 8 -target 8 -bootclasspath "$API" -d saida/classes $(find src saida/gen -name '*.java')
dalvik-exchange --dex --min-sdk-version=26 --output=saida/classes.dex saida/classes
(cd saida && aapt add base.apk classes.dex >/dev/null)
zipalign -f 4 saida/base.apk saida/alinhado.apk
if [ ! -f "$CHAVE" ]; then
  mkdir -p "$(dirname "$CHAVE")"
  keytool -genkeypair -keystore "$CHAVE" -alias "$APELIDO" -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass:env SENHA -keypass:env SENHA -dname "CN=Widget Buds 8"
fi
apksigner sign --ks "$CHAVE" --ks-pass env:SENHA --min-sdk-version 26 --out saida/Widget-Buds-8.apk saida/alinhado.apk
apksigner verify --verbose --min-sdk-version 26 saida/Widget-Buds-8.apk | head -6
ls -l saida/Widget-Buds-8.apk
