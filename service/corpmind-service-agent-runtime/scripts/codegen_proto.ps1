$ErrorActionPreference = "Stop"

$Root = Resolve-Path "$PSScriptRoot\..\.."
$ProtoFile = Join-Path $Root "docs\proto\rag.proto"
$OutDir = Join-Path $PSScriptRoot "..\app\contracts\generated"
$VenvPython = Join-Path $Root ".venv\Scripts\python.exe"

function Test-PythonExecutable {
  param([string]$Command)

  try {
    if ($Command -eq "py") {
      & $Command -V | Out-Null
    } else {
      & $Command -V | Out-Null
    }
    return $true
  } catch {
    return $false
  }
}

New-Item -ItemType Directory -Force -Path $OutDir | Out-Null
New-Item -ItemType File -Force -Path (Join-Path $OutDir "__init__.py") | Out-Null

$PythonCommand = if ((Test-Path $VenvPython) -and (Test-PythonExecutable $VenvPython)) {
  $VenvPython
} elseif ((Get-Command python -ErrorAction SilentlyContinue) -and (Test-PythonExecutable "python")) {
  "python"
} elseif ((Get-Command py -ErrorAction SilentlyContinue) -and (Test-PythonExecutable "py")) {
  "py"
} else {
  throw "No usable Python executable was found."
}

& $PythonCommand -m grpc_tools.protoc `
  -I (Join-Path $Root "docs\proto") `
  --python_out=$OutDir `
  --grpc_python_out=$OutDir `
  $ProtoFile
