# Operação e publicação do Kady

## Ambientes

| Ambiente | Frontend | Backend | Banco |
| --- | --- | --- | --- |
| Testes publicados | Projeto de teste na Vercel | Serviço de teste no Northflank | Branch `teste-northflank` do Neon |
| Produção | Projeto e domínio aprovados | Serviço e revisão aprovados | Branch de produção do Neon |
| Recuperação | Revisão anterior do frontend | Imagem anterior compatível com o schema | Backup do Neon, incluindo `backup-antes-v3-v4`, conforme o incidente |
| Local e CI | Vite ou build local | JAR ou Docker | PostgreSQL descartável |

O Render é a alternativa de backend. `render.yaml` é um modelo para provisionamento e aponta para `main`. Criar ou sincronizar serviços e conectar um projeto Vercel ao GitHub pode disparar um deploy inicial. Mantenha os gatilhos desligados e confirme a revisão e o destino antes de autorizar qualquer publicação.

## Variáveis

| Variável | Serviço e configuração |
| --- | --- |
| `DB_URL` | Backend. URL JDBC do ambiente correto, com TLS para Neon, por exemplo `jdbc:postgresql://<host>/<banco>?sslmode=require`. Confirme a branch e o papel no painel antes de iniciar. |
| `DB_USERNAME`, `DB_PASSWORD` | Backend. Armazene nos segredos da plataforma. A inicialização usa Flyway, portanto o papel precisa das permissões para as migrações aprovadas. |
| `JWT_SECRET` | Backend. Segredo Base64 de pelo menos 32 bytes aleatórios, distinto por ambiente. A rotação invalida os tokens anteriores. |
| `JWT_EXPIRATION_MS` | Backend, opcional. Inteiro positivo, padrão de 3600000 ms. |
| `APP_CORS_ALLOWED_ORIGINS` | Backend. Origens exatas do frontend, separadas por vírgulas, sem barra final ou wildcard. Inclua apenas os domínios de cada ambiente. |
| `PORT` | Backend. Use a porta configurada pela plataforma. Padrão local 8080. No Northflank, a porta do serviço deve coincidir com a porta da aplicação. |
| `VITE_API_URL` | Frontend. URL HTTP(S) absoluta do backend para a qual o bundle deve enviar requisições. Configure no ambiente Vercel que será compilado, inclusive Production se o domínio principal for atualizado. O valor fica público no bundle. |

## Validar e publicar

1. No checkout isolado, confirme o SHA e execute os comandos do README. Rode `docker build -t kady-local .` para validar a imagem. Confira também a auditoria de produção e revise os avisos de dependências transitivas.
2. Para uma publicação autorizada, selecione o SHA aprovado. No Northflank use o Dockerfile da raiz e desative deploy contínuo durante a revisão. Confirme banco, branch e credenciais antes de iniciar o backend. O Flyway executa versões pendentes na inicialização.
3. Na Vercel use Node.js 24, preset Vite, `npm ci --include=dev`, `npm run build` e saída `dist`. Use `frontend` como Root Directory em um checkout da raiz. Se a CLI for executada já de dentro de `frontend`, mantenha o diretório do projeto relativo a essa pasta e confira o vínculo antes de publicar. Preserve a reescrita da SPA definida em `vercel.json`.
4. Verifique a resposta de `GET /`, login, CORS e uma navegação até o treino com contas de teste. `GET /` confirma que o processo responde. Confira a conexão ao banco por meio das operações autorizadas da aplicação e o histórico Flyway pelo procedimento operacional do ambiente.

## Recuperação

Registre antes da publicação a revisão do frontend, a imagem anterior do backend, a branch do banco, a versão do Flyway e o ponto de recuperação. Em caso de regressão, compare primeiro logs e histórico do Flyway. Reverter apenas a aplicação exige confirmar que a revisão anterior funciona com o schema atual. Para avaliar recuperação de dados, restaure um ponto aprovado em uma branch isolada do Neon e compare estrutura e registros antes de considerar qualquer troca de produção. Preserve a base atual e registre a aprovação de qualquer ação que altere os dados.
