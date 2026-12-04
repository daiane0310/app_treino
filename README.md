# Kady

Aplicativo privado para prescrever treinos e acompanhar o que foi realizado por série. O código está em [daiane0310/app_treino](https://github.com/daiane0310/app_treino). O desenvolvimento ocorre em `feature/versao-resultados`.

## Estrutura

| Caminho | Responsabilidade |
| --- | --- |
| `src/main/java/com/apptreino/controller` | Rotas HTTP e contratos de entrada e resposta. |
| `src/main/java/com/apptreino/service` | Prescrição, vínculos, execução, permissões por recurso e transações. |
| `src/main/java/com/apptreino/{dto,model,repository,security}` | Representações da API, entidades, persistência e autenticação. |
| `src/main/resources/db/migration` | Migrações Flyway. V1–V4 são preservadas; novas mudanças usam novas versões. |
| `frontend/src` | Aplicação React, TypeScript e Vite, com páginas por perfil e serviços HTTP. |
| `src/test`, `frontend/tests`, `scripts` | Testes e comandos de validação. |

## Desenvolvimento e validação

Use Java 21, Maven, Node.js 24, npm e Docker. Na raiz, `mvn -B clean verify` executa a suíte Java sem exigir banco. Para incluir Flyway, APIs via MockMvc e concorrência em PostgreSQL real, execute `scripts/test-backend.sh`. O script cria um container PostgreSQL descartável em porta local dinâmica e o remove ao terminar.

```bash
cd frontend
npm ci --include=dev
npm run lint
VITE_API_URL=http://127.0.0.1:18093 npm run build
npx playwright install chromium
npm run test:browser
npm audit --omit=dev
```

Os testes do Chromium usam uma API simulada. Para desenvolvimento interativo, aponte o backend para um PostgreSQL local dedicado, configure as variáveis do [guia operacional](docs/publicacao.md) e inicie com `mvn spring-boot:run`. No frontend, use `VITE_API_URL` com o endereço local do backend antes de executar `npm run dev`.

O workflow **Validação do Kady** verifica PRs e pode ser executado manualmente. Ele não publica serviços. Consulte o [guia operacional](docs/publicacao.md) para configuração, publicação e recuperação.

O [guia da área administrativa](docs/area-administrativa.md) documenta os endpoints e os testes de ponta a ponta.
