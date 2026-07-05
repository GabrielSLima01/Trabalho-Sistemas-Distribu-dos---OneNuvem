$ErrorActionPreference = "Stop"

if (-not (Get-Command node -ErrorAction SilentlyContinue)) {
  throw "Node.js nao encontrado no PATH."
}

Write-Host "Rodando seed do login de teste..."
npm run seed

if ($LASTEXITCODE -ne 0) {
  throw "A seed falhou. Confirme se o PostgreSQL esta ativo e se server.env esta correto."
}

Write-Host ""
Write-Host "Seed local finalizada."
