# Área administrativa

A conta ADMIN acessa o painel em `/admin` após o login. O painel usa contagens do banco e oferece atalhos para usuários, vínculos e catálogo. As listagens usam páginas numeradas a partir de zero, ordenação estável e busca textual sem distinção de maiúsculas e minúsculas.

| Operação | API |
| --- | --- |
| Contagens de alunos, personais e vínculos | `GET /admin/resumo` |
| Listar e filtrar contas | `GET /admin/usuarios?busca=&tipo=&semVinculo=false&pagina=0&tamanho=20` |
| Consultar nome, e-mail e perfil de uma conta | `GET /admin/usuarios/{id}` |
| Listar e buscar por aluno ou personal | `GET /admin/vinculos?busca=&pagina=0&tamanho=20` |
| Listar o catálogo, incluindo itens inativos | `GET /admin/exercicios?busca=&ativo=&pagina=0&tamanho=20` |
| Cadastrar aluno ou personal pela interface | `POST /usuarios` |
| Criar vínculo | `POST /personais/{personalId}/alunos/{alunoId}` |
| Criar ou editar exercício | `POST /exercicios` e `PUT /exercicios/{id}` |

Os filtros `tipo` e `ativo` são opcionais. A paginação aceita até 100 itens por página. O parâmetro `semVinculo=true` retorna somente alunos sem personal. A unicidade do aluno é garantida pela restrição já existente. ADMIN é o único perfil que pode criar vínculos ou alterar o catálogo. A consulta `GET /exercicios` usada pelo Personal segue retornando os itens ativos no formato anterior.

O formulário de cadastro oferece somente ALUNO e PERSONAL. A confirmação de senha é validada na interface. O payload usa o DTO do P0, e nenhuma consulta administrativa inclui senha ou hash. O contrato administrativo existente de `POST /usuarios` permanece compatível com chamadas autorizadas.

Edição e desativação de contas, recuperação de senha, transferência ou remoção de vínculos e exclusão de exercícios ficam fora desta etapa. A desativação de um item do catálogo usa o status existente e preserva as referências de prescrições e execuções.

## Testes e evidências

O GitHub Actions inicia dois bancos descartáveis. Executa a suíte Java no primeiro e aplica as migrations em um schema vazio no segundo, usado pelo JAR e pelo Chromium. O artefato `kady-area-administrativa` contém as cinco telas em 360×800 e 1440×900 com dados fictícios. O teste também verifica as telas em 768×1024.

Para reproduzir localmente, instale as dependências de `frontend` com `npm ci --include=dev` e o Chromium com `npx playwright install chromium`. Execute `KADY_TEST_BROWSER=1 scripts/test-backend.sh` na raiz. As imagens são salvas em `target/admin-screenshots`.
