# Carga datos de demo en el servidor de AcuiMuestra (Render).
# BORRA todas las muestras del servidor y crea 35 muestras ficticias y creíbles.
# Uso (desde la carpeta del proyecto):
#   Borrar y cargar:   powershell -ExecutionPolicy Bypass -File scripts\cargar-datos-demo.ps1
#   Solo borrar:       powershell -ExecutionPolicy Bypass -File scripts\cargar-datos-demo.ps1 -SoloBorrar
#   Solo cargar:       powershell -ExecutionPolicy Bypass -File scripts\cargar-datos-demo.ps1 -SoloCargar
#   Solo contar:       powershell -ExecutionPolicy Bypass -File scripts\cargar-datos-demo.ps1 -SoloContar
# La clave de API se pide al ejecutar; no se guarda en ningún archivo.

param([switch]$SoloBorrar, [switch]$SoloCargar, [switch]$SoloContar)

$ErrorActionPreference = "Stop"
$Base = "https://acuimuestra-app.onrender.com/api/muestras"
$Segura = Read-Host "Clave de API (X-Api-Key, no se muestra al escribir)" -AsSecureString
$Clave = [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($Segura))
if ([string]::IsNullOrWhiteSpace($Clave)) { Write-Host "Sin clave, no se hace nada."; exit 1 }

function Llamar($Metodo, $Url, $Usuario, $Cuerpo = $null) {
    $cabeceras = @{ "X-Api-Key" = $Clave.Trim(); "X-Usuario" = $Usuario }
    if ($null -eq $Cuerpo) {
        return Invoke-RestMethod -Method $Metodo -Uri $Url -Headers $cabeceras -TimeoutSec 120
    }
    $json = $Cuerpo | ConvertTo-Json -Depth 5 -Compress
    $bytes = [System.Text.Encoding]::UTF8.GetBytes($json)
    return Invoke-RestMethod -Method $Metodo -Uri $Url -Headers $cabeceras -Body $bytes `
        -ContentType "application/json; charset=utf-8" -TimeoutSec 120
}

Write-Host "Despertando el servidor (puede tardar hasta 1 minuto)..."
$respuesta = Llamar "GET" $Base "supervisor"
$actuales = @()
foreach ($x in $respuesta) { $actuales += $x }
Write-Host "Muestras actuales en el servidor: $($actuales.Count)"
if ($SoloContar) { exit 0 }

if (-not $SoloCargar) {
    $ok = Read-Host "Se BORRARAN las $($actuales.Count) muestras del servidor. Escribe SI para continuar"
    if ($ok -ne "SI") { Write-Host "Cancelado."; exit 0 }
    foreach ($m in $actuales) { Llamar "DELETE" "$Base/$($m.id)" "supervisor" | Out-Null }
    Write-Host "Borradas: $($actuales.Count)"
    if ($SoloBorrar) { Write-Host "Listo. El servidor quedó vacío."; exit 0 }
} else {
    $ok = Read-Host "Se CARGARAN 35 muestras (hay $($actuales.Count) ahora). Escribe SI para continuar"
    if ($ok -ne "SI") { Write-Host "Cancelado."; exit 0 }
}

$null = Get-Random -SetSeed 2026
$centros = @(
    @{ nombre = "Centro Ficticio Norte";  lat = -41.7480; lon = -73.1050 },
    @{ nombre = "Centro Ficticio Sur";    lat = -41.8120; lon = -73.0480 },
    @{ nombre = "Centro Ficticio Estero"; lat = -41.6930; lon = -72.9870 }
)
$operadores = @("operador", "operador2")
$notas = @("", "", "", "Línea con buena fijación.", "Presencia de algas en la cuelga.", "Mar calmo al momento del muestreo.",
           "Individuos de tamaño parejo.", "Se observan algunas valvas vacías.", "")
$comentariosObs = @(
    "Conteo bajo para el tramo; repetir la muestra en la misma línea.",
    "La foto no permite verificar el conteo, tomar una nueva con mejor luz.",
    "El peso informado no calza con el calibre; revisar el registro.",
    "Posible presencia de cholga, confirmar en terreno antes de validar."
)

# 35 muestras: 22 validadas, 7 pendientes, 3 observadas, 2 corregidas, 1 descartada
$plan = @("VALIDADO") * 22 + @("PENDIENTE") * 7 + @("OBSERVADO") * 3 + @("CORREGIDO") * 2 + @("DESCARTADO")
$ahora = [DateTimeOffset]::Now
$creadas = 0

for ($i = 0; $i -lt $plan.Count; $i++) {
    $estado = $plan[$i]
    $c = $centros[$i % 3]
    $op = $operadores[$i % 2]
    $diasAtras = [math]::Floor((34 - $i) / 3.5)
    $fecha = $ahora.AddDays(-$diasAtras).Date.AddHours(8 + (Get-Random -Maximum 8)).AddMinutes((Get-Random -Maximum 60))
    $fecha = [DateTimeOffset]::new($fecha, $ahora.Offset)
    if ($fecha -gt $ahora) { $fecha = $ahora.AddMinutes(-30 - $i) }
    $conteo = Get-Random -Minimum 90 -Maximum 260
    $calibre = [math]::Round((Get-Random -Minimum 220 -Maximum 480) / 10, 1)
    $peso = [math]::Round($conteo * (Get-Random -Minimum 18 -Maximum 42) / 10, 1)
    $cuerpo = [ordered]@{
        id = [guid]::NewGuid().ToString()
        centro = $c.nombre
        tren = "Tren $(Get-Random -Minimum 1 -Maximum 9)"
        linea = "Línea $(Get-Random -Minimum 1 -Maximum 21)"
        tramoCm = 20
        conteo = $conteo
        observaciones = $notas[(Get-Random -Maximum $notas.Count)]
        calibrePromedioMm = $calibre
        pesoGramos = $peso
        fechaHora = $fecha.ToUnixTimeMilliseconds()
        horaVerificada = $true
        latitud = [math]::Round($c.lat + (Get-Random -Minimum -40 -Maximum 40) / 10000, 6)
        longitud = [math]::Round($c.lon + (Get-Random -Minimum -40 -Maximum 40) / 10000, 6)
        precisionGpsM = Get-Random -Minimum 4 -Maximum 18
    }
    $m = Llamar "POST" $Base $op $cuerpo
    switch ($estado) {
        "VALIDADO"   { Llamar "PATCH" "$Base/$($m.id)/estado" "supervisor" @{ estado = "VALIDADO"; comentario = "" } | Out-Null }
        "DESCARTADO" { Llamar "PATCH" "$Base/$($m.id)/estado" "supervisor" @{ estado = "DESCARTADO"; comentario = "Muestra duplicada por error de registro en terreno." } | Out-Null }
        "OBSERVADO"  { Llamar "PATCH" "$Base/$($m.id)/estado" "supervisor" @{ estado = "OBSERVADO"; comentario = $comentariosObs[$i % $comentariosObs.Count] } | Out-Null }
        "CORREGIDO"  {
            Llamar "PATCH" "$Base/$($m.id)/estado" "supervisor" @{ estado = "OBSERVADO"; comentario = $comentariosObs[$i % $comentariosObs.Count] } | Out-Null
            $cuerpo.conteo = $conteo + (Get-Random -Minimum 8 -Maximum 25)
            $cuerpo.observaciones = "Se repitió el conteo según lo pedido por la supervisora."
            Llamar "PUT" "$Base/$($m.id)" $op $cuerpo | Out-Null
        }
    }
    $creadas++
    Write-Host ("[{0,2}/35] {1,-10} {2} · {3} · {4} · {5} ind." -f $creadas, $estado, $c.nombre, $cuerpo.tren, $cuerpo.linea, $cuerpo.conteo)
}

Write-Host ""
Write-Host "Listo: $creadas muestras cargadas en el servidor."
Write-Host "Ahora, en cada celular de la demo: desinstalar AcuiMuestra (o borrar sus datos) e instalar el APK final."
