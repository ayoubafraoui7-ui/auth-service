# Generates a local dev CA + Auth service TLS certificate for Lab 9 mTLS.
# Requires openssl in PATH. Output files are written to ./certs (gitignored).
param(
    [string]$OutDir = "k8s/certs",
    [string]$Namespace = "msoa-lab"
)

$ErrorActionPreference = "Stop"
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null

# 1. Internal Certificate Authority (CA)
openssl genrsa -out "$OutDir/ca.key" 4096
openssl req -x509 -new -nodes -key "$OutDir/ca.key" -sha256 -days 365 `
    -subj "/CN=MSOA-Internal-CA" -out "$OutDir/ca.crt"

# 2. Auth Service certificate + SANs
$extFile = "$OutDir/auth.ext"
@"
authorityKeyIdentifier=keyid,issuer
basicConstraints=CA:FALSE
keyUsage=digitalSignature,keyEncipherment
extendedKeyUsage=serverAuth,clientAuth
subjectAltName=DNS:auth,DNS:auth.$Namespace.svc.cluster.local,DNS:localhost
"@ | Set-Content -Path $extFile -Encoding ASCII

openssl genrsa -out "$OutDir/auth.key" 2048
openssl req -new -key "$OutDir/auth.key" -subj "/CN=auth" -out "$OutDir/auth.csr"
openssl x509 -req -in "$OutDir/auth.csr" -CA "$OutDir/ca.crt" -CAkey "$OutDir/ca.key" `
    -CAcreateserial -out "$OutDir/auth.crt" -days 365 -sha256 -extfile $extFile

# 3. Export PKCS12 keystore/truststore for Spring Boot (optional)
$storePass = if ($env:MTLS_STORE_PASSWORD) { $env:MTLS_STORE_PASSWORD } else { "changeit" }
openssl pkcs12 -export -in "$OutDir/auth.crt" -inkey "$OutDir/auth.key" `
    -certfile "$OutDir/ca.crt" -out "$OutDir/auth-keystore.p12" -name auth -passout "pass:$storePass"

Write-Output "OK | Generated CA + auth certs in $OutDir"
Write-Output "Next: kubectl create secret generic auth-mtls -n $Namespace --from-file=ca.crt=$OutDir/ca.crt --from-file=tls.crt=$OutDir/auth.crt --from-file=tls.key=$OutDir/auth.key"
