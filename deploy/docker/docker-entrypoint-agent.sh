#!/bin/sh
set -e
if [ -f /etc/tessdata_prefix ]; then
  export TESSDATA_PREFIX="$(cat /etc/tessdata_prefix)"
fi
if [ -d /opt/iris-tessdata ]; then
  export TESSDATA_PREFIX=/opt/iris-tessdata
fi
JAVA_OPTS="${JAVA_OPTS:--Xms64m -Xmx384m -XX:+UseSerialGC -XX:MaxMetaspaceSize=128m}"
OCR_ENABLED="${IRIS_OCR_ENABLED:-false}"
echo "OCR TESSDATA_PREFIX=${TESSDATA_PREFIX} enabled=${OCR_ENABLED}"
echo "JAVA_OPTS=${JAVA_OPTS}"
exec java $JAVA_OPTS -jar /app/app.jar \
  --iris.ocr.enabled="${OCR_ENABLED}" \
  --iris.ocr.data-path="${TESSDATA_PREFIX}" \
  --iris.ocr.language=chi_sim+eng
