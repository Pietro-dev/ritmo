select * from usuario;
select * from disciplina;
select * from auditorias;
select * from pergunta;
select * from topico;
select * from sessao_estudo;
select * from revisao_obrigatoria;
select * from item_sessao;

WITH usuario_base AS (
    SELECT email AS usuario_email, email_hash AS usuario_email_hash
    FROM usuario
    ORDER BY id
    LIMIT 1
),
     logs (ordem, acao, descricao) AS (
         VALUES
             (0, 'LOGIN', 'Login realizado com sucesso.'),
             (1, 'CONSULTAR_AUDITORIAS', 'Consulta ao histórico de auditoria.'),
             (2, 'CRIAR_DISCIPLINA', 'Disciplina criada.'),
             (3, 'ATUALIZAR_DISCIPLINA', 'Disciplina atualizada.'),
             (4, 'CRIAR_TOPICO', 'Tópico criado.'),
             (5, 'CRIAR_PERGUNTA', 'Pergunta criada.'),
             (6, 'CRIAR_SESSAO', 'Sessão de estudo criada.'),
             (7, 'INICIAR_SESSAO', 'Sessão de estudo iniciada.'),
             (8, 'CONCLUIR_SESSAO', 'Sessão de estudo concluída.'),
             (9, 'LOGOUT', 'Logout realizado com sucesso.')
     )
INSERT INTO auditorias (
    usuario_email,
    usuario_email_hash,
    acao,
    descricao,
    data_hora
)
SELECT
    u.usuario_email,
    u.usuario_email_hash,
    l.acao,
    l.descricao,
    (CURRENT_TIMESTAMP AT TIME ZONE 'America/Sao_Paulo')
        - INTERVAL '7 months'
        + (l.ordem * INTERVAL '1 minute')
FROM usuario_base u
         CROSS JOIN logs l;

