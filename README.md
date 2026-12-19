# NomePermanente (Bukkit/Spigot 1.20.1 — compativel com Arclight)

Plugin simples para escolha de **nome permanente** ao entrar no servidor:
- Ao entrar sem nome escolhido, o jogador ve o aviso na tela **"Escolha um nome para continuar"** e fica impedido de se mover, quebrar/colocar blocos, falar no chat ou usar outros comandos.
- Comando `/nome Noah` exibe a confirmacao com botoes clicaveis **`[CONFIRMAR]`** e **`[NEGAR]`**.
- Ao confirmar, salva o nome permanentemente por UUID em `plugins/NomePermanente/nomes.yml`, aplica no **Tab** (mantendo o rosto da skin) e no **chat**.
- Ao negar, exibe novamente **"Escolha um nome para continuar"** na tela.
- Comando de admin: `/nomereset <jogador>` (OP).

## Como gerar o arquivo `.jar`

### Opcao 1 — Sem instalar nada (GitHub Actions)
1. Crie um repositorio no GitHub e envie os arquivos deste `.zip` (incluindo a pasta `.github/`).
2. Abra a aba **Actions** → selecione **Build NomePermanente** → clique em **Run workflow** (ou aguarde rodar no push).
3. Ao finalizar, baixe o artefato **`NomePermanente-1.20.1`** e extraia o `NomePermanente-1.20.1.jar`.

### Opcao 2 — No seu computador (JDK 17 + Maven)
```bash
mvn clean package
```
O `.jar` final sera criado em `target/NomePermanente-1.20.1.jar`.

## Instalacao no servidor (EnxadaHost)
1. Coloque `NomePermanente-1.20.1.jar` na pasta `plugins/`.
2. Reinicie o servidor.
3. Para personalizar mensagens ou limites de tamanho, edite `plugins/NomePermanente/config.yml`.
