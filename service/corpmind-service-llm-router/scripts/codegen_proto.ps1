$ErrorActionPreference = "Stop"

$Root = Resolve-Path "$PSScriptRoot\..\.."
$ProtoFile = Join-Path $Root "docs\proto\rag.proto"
$OutDir = Join-Path $PSScriptRoot "..\app\contracts\generated"

New-Item -ItemType Directory -Force -Path $OutDir | Out-Null

python -m grpc_tools.protoc `
  -I (Join-Path $Root "docs\proto") `
  --python_out=$OutDir `
  --grpc_python_out=$OutDir `
  $ProtoFile
