# Запуск BudgetPilot в Docker одной командой (Windows). Вызывается из start.cmd в корне проекта.
#  1. Создаёт .env со случайными паролем Postgres и JWT-секретом, если его нет.
#  2. Проверяет Docker и при необходимости запускает Docker Desktop.
#  3. Собирает и запускает весь стек (docker compose up --build -d).
#  4. Ждёт, пока сервисы поднимутся, и печатает адреса.
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
Set-Location $root

function Step($text) { Write-Host ''; Write-Host "==> $text" -ForegroundColor Cyan }
function Fail($text) { Write-Host ''; Write-Host "ОШИБКА: $text" -ForegroundColor Red; exit 1 }

function RandomString([int]$length) {
    $chars = 'abcdefghijkmnopqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789'
    $bytes = New-Object byte[] $length
    [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
    -join ($bytes | ForEach-Object { $chars[$_ % $chars.Length] })
}

# ---------------------------------------------------------------- .env
Step 'Файл с секретами .env'
if (Test-Path .env) {
    Write-Host 'Уже есть, оставляю как есть.'
} else {
    $lines = Get-Content .env.example -Encoding UTF8 | ForEach-Object {
        if ($_ -match '^POSTGRES_PASSWORD=') { "POSTGRES_PASSWORD=$(RandomString 24)" }
        elseif ($_ -match '^JWT_SECRET=') { "JWT_SECRET=$(RandomString 64)" }
        else { $_ }
    }
    # Без BOM: Spring читает .env как properties, BOM испортил бы первую строку
    [IO.File]::WriteAllText((Join-Path $root '.env'), (($lines -join "`n") + "`n"), (New-Object Text.UTF8Encoding $false))
    Write-Host 'Создан .env со случайным паролем базы и JWT-секретом.'
}

# ---------------------------------------------------------------- Docker
Step 'Проверка Docker'
if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
    Fail 'Docker не установлен. Установите Docker Desktop: https://www.docker.com/products/docker-desktop/ и запустите start.cmd снова.'
}
docker info *> $null
if ($LASTEXITCODE -ne 0) {
    $desktop = @(
        "$env:ProgramFiles\Docker\Docker\Docker Desktop.exe",
        "$env:LOCALAPPDATA\Programs\DockerDesktop\Docker Desktop.exe"
    ) | Where-Object { Test-Path $_ } | Select-Object -First 1
    if ($desktop) {
        Write-Host 'Docker Desktop не запущен — запускаю и жду (до 3 минут)...'
        Start-Process $desktop
    } else {
        Write-Host 'Запустите Docker Desktop вручную, жду (до 3 минут)...'
    }
    for ($i = 0; $i -lt 60; $i++) {
        Start-Sleep 3
        docker info *> $null
        if ($LASTEXITCODE -eq 0) { break }
    }
    if ($LASTEXITCODE -ne 0) { Fail 'Docker так и не запустился. Откройте Docker Desktop, дождитесь «Engine running» и запустите start.cmd снова.' }
}
Write-Host 'Docker работает.'

# ---------------------------------------------------------------- сборка и запуск
Step 'Сборка и запуск (первый раз 5–15 минут: скачиваются образы и зависимости)'
docker compose up --build -d
if ($LASTEXITCODE -ne 0) { Fail 'docker compose не смог собрать или запустить проект. Текст ошибки — выше, подсказки — в DEPLOY.md, раздел «Если что-то не так».' }

# ---------------------------------------------------------------- ожидание
Step 'Жду, пока поднимутся сервисы (до 4 минут)'
$services = 'authservice', 'groupservice', 'transactionservice', 'apigateway'
$ready = @()
for ($i = 0; $i -lt 80 -and $ready.Count -lt $services.Count; $i++) {
    Start-Sleep 3
    foreach ($s in $services) {
        if ($ready -contains $s) { continue }
        $log = docker compose logs --no-log-prefix $s 2>$null | Out-String
        if ($log -match 'Started \w+Application') { $ready += $s; Write-Host "  $s — готов" }
    }
}
if ($ready.Count -lt $services.Count) {
    $left = ($services | Where-Object { $ready -notcontains $_ }) -join ', '
    Fail "Не дождался: $left. Посмотрите логи: docker compose logs $left"
}

Write-Host ''
Write-Host 'Готово!' -ForegroundColor Green
Write-Host '  Сайт:      http://localhost:3000'
Write-Host '  REST API:  http://localhost:8000'
Write-Host '  Демо-вход: mikhail@kopilka.by (а также anna@, maria@, dmitry@, admin@kopilka.by), пароль demo1234'
Write-Host ''
Write-Host 'Остановить: docker compose stop     Запустить снова: start.cmd или docker compose up -d'
Start-Process 'http://localhost:3000'
