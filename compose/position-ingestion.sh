#!/bin/sh
# Prepares the TLS files of the simulated device and starts position-ingestion.
set -eu

# 1. The application reads the client certificate from a PKCS12 file without password
openssl pkcs12 -export -passout pass: -inkey /certs/device.key -in /certs/device.pem -out /tmp/device.p12

# 2. The broker only lets a device publish to the topic of its own id, which is the CN of its certificate
device_id=$(openssl x509 -in /certs/device.pem -noout -subject -nameopt multiline \
    | sed -n 's/^ *commonName *= //p')
export MQTT_CLIENT_ID="${MQTT_CLIENT_ID:-$device_id}"
export MQTT_TOPIC="${MQTT_TOPIC:-/devices/$device_id/data/position}"

# 3. Trust the CA of the broker, on top of the public ones
cp "$JAVA_HOME/lib/security/cacerts" /tmp/truststore
keytool -importcert -noprompt -alias broker-ca -file /certs/broker-ca.crt \
    -keystore /tmp/truststore -storepass changeit

echo "Device $device_id publishing to $MQTT_URL"
exec java -Djavax.net.ssl.trustStore=/tmp/truststore -Djavax.net.ssl.trustStorePassword=changeit -jar /app/app.jar
