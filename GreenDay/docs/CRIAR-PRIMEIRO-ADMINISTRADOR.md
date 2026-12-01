# Criar o primeiro administrador do GreenDay

O GreenDay aceita criar ou promover a primeira conta `ADMIN` por configuração de ambiente. O bootstrap só executa quando ainda não existe nenhum usuário com `role = ADMIN`.

## Opção A — promover uma conta que já existe

1. Cadastre a conta normalmente no GreenDay.
2. Configure `GREENDAY_ADMIN_EMAIL` com o mesmo e-mail da conta.
3. Reinicie a aplicação.

Se ainda não houver nenhum administrador, essa conta será promovida para `ADMIN` e ativada. A senha existente será preservada. Para este caso, não é necessário configurar `GREENDAY_ADMIN_PASSWORD`.

## Opção B — criar uma conta administrativa nova

Configure estas variáveis no ambiente do processo que inicia o Spring Boot:

- `GREENDAY_ADMIN_EMAIL`: e-mail da nova conta.
- `GREENDAY_ADMIN_PASSWORD`: senha forte com pelo menos 12 caracteres.
- `GREENDAY_ADMIN_NAME`: nome exibido (opcional; padrão `Administrador GreenDay`).

A senha é codificada com BCrypt antes de ser salva. Ela não é escrita em logs nem armazenada em `application.properties`.

### Windows PowerShell

Execute na mesma janela em que iniciará a aplicação:

```powershell
$env:GREENDAY_ADMIN_EMAIL = "admin@seu-dominio.com"
$env:GREENDAY_ADMIN_PASSWORD = "Coloque-Uma-Senha-Forte-Aqui"
$env:GREENDAY_ADMIN_NAME = "Administrador GreenDay"
./gradlew.bat bootRun
```

Substitua o e-mail e a senha pelos seus próprios valores. Evite salvar a senha no repositório ou compartilhar capturas de tela que mostrem essas variáveis.

### IntelliJ IDEA

1. Abra **Run > Edit Configurations...**.
2. Selecione a configuração de execução da aplicação GreenDay.
3. Em **Environment variables**, adicione as variáveis acima.
4. Salve e inicie a aplicação.

Se a conta com o e-mail configurado já existir, o sistema promove essa conta e mantém sua senha atual. Se não existir, cria uma nova e exige `GREENDAY_ADMIN_PASSWORD` com pelo menos 12 caracteres.

## Segurança e comportamento

- Se não houver configuração de bootstrap, a aplicação inicia normalmente e não cria usuário algum.
- Se já existir pelo menos um `ADMIN`, o bootstrap não altera usuários nem redefinirá senhas em futuras inicializações.
- O cadastro público continua criando apenas usuários `PRODUTOR`.
- Após entrar, confirme que a conta tem role `ADMIN` e que o menu de usuários está disponível.
- Depois de criar o primeiro administrador, você pode remover as variáveis `GREENDAY_ADMIN_EMAIL` e `GREENDAY_ADMIN_PASSWORD` do ambiente de execução.

## Alternativa manual

O script `docs/promover-administrador.sql` continua disponível para promover manualmente uma conta criada anteriormente.
