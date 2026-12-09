# Упаковка проекта для переноса на другой компьютер (Windows 10+).
# Создаёт рядом с папкой проекта архив BudgetPilot-ГГГГ-ММ-ДД.zip без того, что пересоздаётся при сборке,
# без секретов (.env), истории git, настроек IDE и посторонних материалов.
# Запуск: powershell -ExecutionPolicy Bypass -File scripts\pack.ps1
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$parent = Split-Path $root -Parent
$name = Split-Path $root -Leaf
$zip = Join-Path $parent ("BudgetPilot-{0:yyyy-MM-dd}.zip" -f (Get-Date))
if (Test-Path $zip) { Remove-Item $zip }

$exclude = @(
    'node_modules', 'target', 'dist', '.git', '.idea', '.claude', '.vscode',  # пересоздаётся или не нужно
    '.env',                                                                   # секреты: на новом месте создаст start.cmd
    "$name/1", "$name/donk", "$name/theend", "$name/_tmpshots",               # отчёты, записка, временные скриншоты
    '*.sql.bak', 'BudgetPilot-old-docker-db-*.sql'                            # старые дампы базы — не часть проекта
)
$tarArgs = @('-a', '-c', '-f', $zip)
foreach ($e in $exclude) { $tarArgs += "--exclude=$e" }
$tarArgs += $name

Push-Location $parent
try { & tar.exe @tarArgs } finally { Pop-Location }
if ($LASTEXITCODE -ne 0) { throw 'tar завершился с ошибкой' }

$size = [math]::Round((Get-Item $zip).Length / 1MB, 1)
Write-Host "Готово: $zip ($size МБ)"
Write-Host 'Перенесите архив на другой компьютер, распакуйте и запустите start.cmd (Windows) или ./start.sh (Linux/macOS).'
