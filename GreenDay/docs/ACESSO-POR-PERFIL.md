# Acesso por perfil no GreenDay

O GreenDay utiliza duas funções (`Role`):

- `ADMIN`: administrador do sistema. É o único perfil autorizado a abrir `/usuarios` e a listar, editar, ativar, desativar ou excluir contas.
- `PRODUTOR`: usuário normal. Pode usar as funcionalidades permitidas da própria conta e das propriedades que lhe pertencem, mas não pode administrar usuários.

## Regras implementadas

1. O cadastro público por formulário, API ou Google cria novas contas como `PRODUTOR`.
2. O campo `role` não faz parte do DTO de cadastro/edição do próprio perfil, então um usuário normal não pode elevar seus próprios privilégios enviando um campo extra no JSON.
3. A autorização da gestão de usuários é aplicada no `SecurityConfig` e novamente nos controllers com `@PreAuthorize`; esconder o link no menu é apenas uma melhoria de interface, não a proteção real.
4. Um administrador não pode alterar o próprio perfil pela lista, desativar a própria conta nem excluí-la por essa operação.
5. O sistema impede rebaixar, desativar ou excluir o último administrador ativo.
6. Um administrador pode promover um usuário normal a `ADMIN` pela tela de edição, e pode rebaixar/desativar outros administradores desde que reste pelo menos um administrador ativo.

## Como criar o primeiro administrador

Por segurança, não existe um cadastro público com opção `ADMIN`. Para promover uma conta inicial:

1. Inicie o GreenDay e crie sua conta normalmente pela tela de cadastro.
2. Abra o MySQL Workbench ou o cliente MySQL e selecione o banco `greenday`.
3. Troque o e-mail de exemplo pelo e-mail exato da conta que você criou e execute:

```sql
USE greenday;

UPDATE usuarios
SET role = 'ADMIN', ativo = TRUE
WHERE email = 'seu-email@exemplo.com';

SELECT id, nome, email, role, ativo
FROM usuarios
WHERE email = 'seu-email@exemplo.com';
```

4. Confirme que o resultado apresenta `role = ADMIN` e `ativo = 1`.
5. Saia da conta e entre novamente para gerar uma autenticação com a função atualizada.

Se o `UPDATE` afetar zero linhas, confira se o usuário já foi cadastrado e se o e-mail está correto. Não compartilhe senhas ou tokens em capturas de tela ou repositórios.

## Teste manual de autorização

1. Entre com uma conta `PRODUTOR` e confirme que o link **Usuários** não aparece no menu.
2. Digite `/usuarios` diretamente na barra de endereço: o servidor deve negar o acesso.
3. Tente chamar `/api/usuarios/admin/todos` como `PRODUTOR`: o servidor deve negar o acesso.
4. Entre com uma conta `ADMIN`: a lista e as operações de gerenciamento devem estar disponíveis.
5. Como administrador, tente desativar/rebaixar o único administrador ativo: a operação deve ser recusada com uma mensagem explicativa.
6. Confirme que cadastro normal e login Google continuam criando contas com `PRODUTOR`.
