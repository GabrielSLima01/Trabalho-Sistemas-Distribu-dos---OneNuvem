$ErrorActionPreference = "Stop"

if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
  throw "Docker nao encontrado no PATH."
}

Push-Location (Join-Path $PSScriptRoot "..")
try {
  Write-Host "Subindo PostgreSQL do Docker Compose..."
  docker compose up -d postgres

  if ($LASTEXITCODE -ne 0) {
    throw "Falha ao iniciar o PostgreSQL pelo Docker Compose."
  }

  Write-Host "Aplicando seed SQL..."
  Get-Content -Raw seed.sql | docker compose exec -T postgres psql -U postgres -d projeto_sd -v ON_ERROR_STOP=1

  if ($LASTEXITCODE -ne 0) {
    throw "A seed falhou. Confirme se o container postgres esta ativo."
  }

  Write-Host ""
  Write-Host "Login de teste criado/atualizado:"
  Write-Host "Email: teste@onenuvem.local"
  Write-Host "Senha: Teste@123"
} finally {
  Pop-Location
}
