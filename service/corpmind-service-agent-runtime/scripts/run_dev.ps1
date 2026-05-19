$Root = Resolve-Path "$PSScriptRoot\.."
$VenvPython = Resolve-Path "$Root\..\..\.venv\Scripts\python.exe" -ErrorAction SilentlyContinue

$env:PYTHONPATH = "$Root"

function Test-PythonExecutable {
  param([string]$Command)

  try {
    & $Command -V | Out-Null
    return $true
  } catch {
    return $false
  }
}

if ($VenvPython -and (Test-PythonExecutable $VenvPython)) {
  & $VenvPython -m uvicorn app.main:app --host 0.0.0.0 --port 8091 --reload
  exit $LASTEXITCODE
}

if ((Get-Command python -ErrorAction SilentlyContinue) -and (Test-PythonExecutable "python")) {
  python -m uvicorn app.main:app --host 0.0.0.0 --port 8091 --reload
  exit $LASTEXITCODE
}

if ((Get-Command py -ErrorAction SilentlyContinue) -and (Test-PythonExecutable "py")) {
  py -m uvicorn app.main:app --host 0.0.0.0 --port 8091 --reload
  exit $LASTEXITCODE
}

throw "No usable Python executable was found."
