-- 1) Crie a conta pela tela normal de cadastro primeiro.
-- 2) Substitua o e-mail abaixo pelo e-mail exato da conta que deve ser ADMIN.
-- 3) Execute no banco greenday e confirme o resultado antes de sair do cliente SQL.

USE greenday;

UPDATE usuarios
SET role = 'ADMIN', ativo = TRUE
WHERE email = 'seu-email@exemplo.com';

SELECT id, nome, email, role, ativo
FROM usuarios
WHERE email = 'seu-email@exemplo.com';
