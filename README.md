# Ritmo

Ritmo é uma aplicação web para organizar disciplinas e tópicos e realizar sessões curtas de estudo ativo, com perguntas, autoavaliação e agenda de revisões. A aplicação usa Java 21, Spring Boot, Spring MVC, Thymeleaf, Spring Security e PostgreSQL.

## Arquitetura e persistência

O backend segue o padrão MVC organizado em camadas de apresentação (controllers e templates Thymeleaf), negócio (services e DTOs) e persistência (entidades JPA e repositórios Spring Data). O banco é PostgreSQL; o Flyway controla as alterações do schema e o Hibernate valida o mapeamento, sem atualizar o schema automaticamente.

## Integrações externas

A aplicação usa a API transacional do **Brevo** para enviar e-mails de confirmação de conta, recuperação de senha e autorização parental. A aceitação da requisição pelo Brevo não garante a entrega na caixa de entrada; em caso de falha, não há provedor alternativo automático.

No dashboard, a **Quotable API** fornece frases motivacionais em inglês e a **DeepL API** tenta traduzi-las para português do Brasil. Se a frase ou a tradução não estiver disponível, o sistema exibe uma frase local. A chave da DeepL é opcional; essas consultas não enviam dados pessoais dos estudantes.

O diagrama abaixo representa as tabelas criadas pelas migrations:

```mermaid
erDiagram
    USUARIO {
        bigint id PK
        varchar nome
        varchar email
        varchar senha
        varchar role
        varchar status
        timestamp data_cadastro
        timestamp termo_aceito_em
    }
    DISCIPLINA {
        bigint id PK
        varchar nome
        bigint usuario_id FK
    }
    TOPICO {
        bigint id PK
        varchar nome
        bigint disciplina_id FK
    }
    PERGUNTA {
        bigint id PK
        text enunciado
        text gabarito
        bigint topico_id FK
    }
    SESSAO_ESTUDO {
        bigint id PK
        bigint usuario_id FK
        int duracao_minutos
        varchar status
        varchar tipo
        timestamp criada_em
        timestamp inicio_em
        timestamp fim_em
    }
    ITEM_SESSAO {
        bigint id PK
        bigint sessao_id FK
        bigint pergunta_id FK
        int posicao
        text enunciado_snapshot
        text gabarito_snapshot
        text resposta_estudante
        varchar autoavaliacao
    }
    REVISAO_OBRIGATORIA {
        bigint id PK
        bigint usuario_id FK
        bigint sessao_origem_id FK
        bigint sessao_revisao_id FK
        bigint topico_id_snapshot
        varchar etapa
        date agendada_para
        date concluida_em
    }
    AUDITORIAS {
        bigint id PK
        varchar usuario_email
        varchar acao
        varchar descricao
        timestamp data_hora
    }
    USUARIO ||--o{ DISCIPLINA : possui
    DISCIPLINA ||--o{ TOPICO : organiza
    TOPICO ||--o{ PERGUNTA : contem
    USUARIO ||--o{ SESSAO_ESTUDO : realiza
    SESSAO_ESTUDO ||--o{ ITEM_SESSAO : contem
    PERGUNTA o|--o{ ITEM_SESSAO : referencia
    USUARIO ||--o{ REVISAO_OBRIGATORIA : possui
    SESSAO_ESTUDO ||--o{ REVISAO_OBRIGATORIA : origina
    SESSAO_ESTUDO o|--o{ REVISAO_OBRIGATORIA : atende
```

As sessões duram 5, 15 ou 30 minutos. Se uma tentativa for interrompida ou expirar, ela retorna a pendente e as respostas daquela tentativa são descartadas. O dashboard separa **minutos planejados** do tempo real entre início e conclusão das sessões concluídas. As autoavaliações são percepções declaradas pelo estudante, não uma correção automática das respostas.

O cadastro registra o aceite dos termos e políticas. Senhas são armazenadas com BCrypt e as operações de conteúdo são limitadas aos dados do usuário autenticado. Registros de auditoria anteriores a seis meses são removidos diariamente às 03:00, conforme o fuso horário do servidor. A adequação desse prazo à política institucional e às obrigações legais deve ser confirmada pelo responsável pelo tratamento.

Na exclusão de uma conta, as auditorias do titular deixam de conter o identificador do ator, o e-mail, seu hash, IP e navegador; registros em que ele era o alvo preservam o administrador executor. Ações, horários, descrições e filtros são mantidos. Descrições históricas podem conter informações pessoais inseridas antes dessa mudança e exigem revisão específica. Novos registros não incluem textos livres de disciplinas, tópicos ou motivos. A revelação de e-mails é limitada a 10 tentativas por administrador por minuto, compartilhadas entre as telas de usuários e auditorias; o contador fica na memória de cada instância e é reiniciado com a aplicação.

Na tela de login, contas pendentes podem solicitar um novo link de confirmação de e-mail. Cada link vale 24 horas. Se não houver link válido, o cadastro pendente é removido na limpeza diária e deve ser iniciado novamente; para crianças, isso inclui uma nova autorização do responsável.

## Pré-requisitos

- JDK 21
- Docker Desktop com Docker Compose, para o PostgreSQL local persistente

## Configuração e execução local (Windows PowerShell)

1. Copie `.env.example` para `.env` e substitua `DEV_DB_PASSWORD` e `APP_ADMIN_DEV_SENHA` por valores fortes locais. O arquivo `.env` é ignorado pelo Git.
2. Inicie o banco:

   ```powershell
   docker compose up -d postgres
   ```

   O Compose mantém os dados no volume nomeado `ritmo-postgres-data`, que sobrevive a reinicializações e à recriação do container.

3. Carregue as variáveis do arquivo `.env` no processo do PowerShell e execute a aplicação:

   ```powershell
   Get-Content .env | ForEach-Object {
       if ($_ -match '^([^#=]+)=(.*)$') {
           [Environment]::SetEnvironmentVariable($matches[1], $matches[2], 'Process')
       }
   }
   .\mvnw.cmd spring-boot:run
   ```

   O perfil padrão é `dev`. No primeiro início, o Flyway cria/valida o schema e a aplicação cria a conta administrativa configurada por `APP_ADMIN_EMAIL`, `APP_ADMIN_NOME` e `APP_ADMIN_DEV_SENHA`, caso ela ainda não exista. Alterar a senha no `.env` não redefine uma conta já criada.

   Para confirmação de e-mail, recuperação de senha e autorização parental, configure a API de e-mails transacionais do Brevo. Crie uma chave de API e verifique um remetente na conta Brevo; configure `BREVO_API_KEY`, `BREVO_FROM` (endereço verificado), `APP_PUBLIC_BASE_URL` e, opcionalmente, `BREVO_FROM_NAME` (padrão: `Ritmo`). No Render, configure essas variáveis no ambiente do serviço. Não inclua a chave no repositório. Os links enviados apontam para `APP_PUBLIC_BASE_URL`. A aplicação aguarda o aceite da API, o que não garante a entrega na caixa de entrada. Se o envio falhar, a operação retorna erro; não há provedor alternativo automático.

   **Para executar pelo IntelliJ IDEA**, o arquivo `.env` não é carregado automaticamente. Em **Run → Edit Configurations → Environment variables**, adicione `DEV_DB_URL`, `DEV_DB_USERNAME`, `DEV_DB_PASSWORD`, `APP_ADMIN_DEV_SENHA`, `EMAIL_ENCRYPTION_KEY`, `BREVO_API_KEY`, `BREVO_FROM` e `APP_PUBLIC_BASE_URL` com os valores do seu `.env` (e, opcionalmente, `BREVO_FROM_NAME`, `APP_ADMIN_EMAIL`, `APP_ADMIN_NOME` e `DEEPL_AUTH_KEY`). Guarde a `EMAIL_ENCRYPTION_KEY`: trocá-la torna ilegíveis os e-mails já gravados. Reinicie a aplicação após salvar a configuração.

4. Abra `http://localhost:8080`, cadastre uma conta de estudante e percorra o fluxo: disciplina → tópico → perguntas → bloco de estudo → respostas e autoavaliação → revisões e dashboard.

`DEEPL_AUTH_KEY` é opcional; se não for configurada ou a integração externa falhar, a aplicação usa suas frases locais. Não use dados pessoais reais na demonstração.

## Testes

Os testes que carregam a aplicação ou acessam o banco precisam do PostgreSQL ativo e das variáveis de ambiente da configuração de desenvolvimento:

```powershell
.\mvnw.cmd clean test '-Dtest=*Test,!*IntegrationTest,!RitmoApplicationTests'
```

O comando acima executa os testes unitários com nome terminado em `Test`, sem iniciar os testes de integração e de contexto que exigem PostgreSQL.

O relatório JaCoCo é gerado em `target\site\jacoco\index.html`. Confira a coluna **Coverage** do projeto e de cada classe relevante; o percentual é cobertura de linhas de código, não quantidade de testes. O build exige no mínimo 52% de cobertura de linhas no projeto. Para executar também os testes de integração, configure o PostgreSQL e as variáveis de ambiente e rode `.\mvnw.cmd clean verify`. A execução da suíte não substitui uma avaliação de usabilidade nem comprova eficácia educacional.

## Perfil de produção

Ative explicitamente `SPRING_PROFILES_ACTIVE=prod` e configure `PROD_DATASOURCE_URL`, `PROD_DATASOURCE_USERNAME`, `PROD_DATASOURCE_PASSWORD` e `APP_ADMIN_PROD_SENHA` no ambiente de implantação. O perfil de produção valida o schema por Hibernate e usa as migrations Flyway; os segredos não devem ser incluídos no repositório.
