# Publicação conjunta do Kady em teste

Base publicada para a revisão: `4945af4d0d9bf123d7ba0a69d5055c38153e8d3b`. A validação conjunta deve usar um único SHA em todos os serviços. A publicação depende de autorização separada.

## Preparação e recuperação

1. Fixe o SHA combinado que passou no GitHub Actions. Confirme a imagem atual de `kady-backend-teste` no Northflank e a publicação atual de `app-treino-teste` na Vercel para poder revertê-las.
2. Identifique a branch `teste-northflank` no Neon, confirme a V5 e o ponto de recuperação imediatamente anterior à publicação. Em cópia descartável, valide a atualização a partir da V5 com contas, senhas, vínculos, prescrições e execuções representativos.
3. Confirme os segredos do ambiente de teste no painel da plataforma. Mantenha credenciais distintas para banco, autenticação, e-mail e armazenamento. Use o endereço de teste da Vercel para CORS, primeiro acesso e recuperação de senha. A configuração simulada atende aos testes automatizados. A ativação de provedores depende de decisão e credenciais próprias.
4. Após autorização para publicação e para migrations remotas, atualize primeiro o backend de teste no Northflank. As migrations pendentes são aplicadas pelo Flyway na inicialização. Verifique o histórico e a saúde da API antes de atualizar o frontend.
5. Vincule uma cópia isolada do mesmo SHA a `app-treino-teste` na Vercel. Verifique Node.js 24 e `VITE_API_URL` no ambiente Production do projeto de teste. Publique manualmente no endereço de teste e confira login, edição da ficha, execução, PWA e isolamento entre perfis. Use contas e arquivos fictícios.
6. Em caso de falha, interrompa a publicação. Restaure primeiro o frontend anterior. Antes de restaurar o backend anterior, verifique sua compatibilidade com o esquema resultante. Para recuperação do banco, restaure o ponto aprovado em uma branch isolada e compare dados e histórico antes de autorizar qualquer troca de conexão.

## Esquema e configuração

| Versão | Alteração | Tratamento do legado |
|---|---|---|
| V6 | Estado da conta, CPF, nascimento, versão de sessão, registro administrativo e links de autenticação | Preserva hashes, status ativo e sessões antigas. CPF e nascimento continuam opcionais para dados legados. |
| V7 | Propriedade no catálogo de exercícios e tabela de modelos | Exercícios existentes continuam no catálogo geral. Fichas copiadas têm prescrições e séries próprias. |
| V9 | Metadados de mídia e fila de remoção de objetos | Arquivos ficam fora do PostgreSQL. A V9 preserva prescrições e resultados existentes. |
| V10 | Delimitação de vínculos por período e referência explícita em novos treinos | Mantém datas existentes. Quando a data não puder ser comprovada, o início verificado permanece vazio. |

O descarte de execução usa o estado CANCELADO e o cronômetro usa os horários já persistidos na V1. Essa frente dispensa uma V8. Aplique as novas migrations conjuntamente em ordem crescente a partir da V5.

- E-mails reais requerem domínio verificado, origem HTTPS do frontend, remetente e uma chave restrita ao ambiente. Configure `APP_CONTAS_EMAIL_PROVEDOR=resend`, `APP_CONTAS_EMAIL_ORIGEM`, `APP_CONTAS_EMAIL_REMETENTE` e `APP_CONTAS_EMAIL_CHAVE` só após autorização. Os testes usam o simulador em loopback.
- Mídia no Supabase requer bucket privado e credenciais dedicadas. Configure `APP_MEDIA_STORAGE=supabase`, `APP_MEDIA_SUPABASE_URL`, `APP_MEDIA_SUPABASE_BUCKET` e `APP_MEDIA_SUPABASE_KEY` exclusivamente no backend. Preserve backup do banco e dos arquivos de mídia.
- Confirme o ponto de recuperação antes de habilitar a nova versão. Um deploy anterior pode não interpretar os estados novos ou o histórico de vínculos. Em caso de reversão, suspenda novas gravações antes de decidir entre restauração isolada e uma correção progressiva.

## Regras de vínculo aprovadas em 11 de dezembro de 2026

- **Sessão que atravessa o encerramento.** Se iniciada antes e concluída depois do encerramento, a sessão permanece integralmente acessível ao Aluno e fica fora do acesso do antigo Personal.
- **Correção de vínculo com histórico.** Cada caso deve passar por análise individual, com preservação de autoria, registros e datas originais. O fluxo administrativo de correção automática continua restrito a vínculos sem atividade.
- **Transferência.** A operação preserva o histórico e aplica a cada Personal o escopo de seu período. A transferência registra o operador, o motivo e o instante de corte, preservando a associação original de treinos e snapshots.

## Fornecedores para avaliação

- **E-mail.** Comparar Resend por API e Brevo por API ou SMTP. Confirmar domínio verificado, SPF/DKIM/DMARC, cotas e retenção de logs. Para um piloto abaixo da franquia e com domínio existente, orçamento inicial de US$ 0/mês para envio. Confirmar preços vigentes antes de contratar. [Resend](https://resend.com/pricing) · [Brevo](https://www.brevo.com/pricing/)
- **Mídia privada.** Comparar R2, com API compatível com S3 e cobrança por armazenamento/operações, e Supabase Storage, com cobrança que também depende do tráfego e do plano. Para dimensionar o piloto, propor até 3 MiB por imagem e 20 MiB por vídeo, com vídeos de até 60 segundos como regra de uso. Cem vídeos no limite ocupam aproximadamente 1,95 GiB, antes de imagens ou versões. No R2 Standard, 10 GB-mês de armazenamento, 1 milhão de operações classe A e 10 milhões de operações classe B por mês estão incluídos na franquia, com saída para Internet gratuita. O piloto estimado cabe na franquia de armazenamento do R2. O preço documentado para novas assinaturas a partir de 1º de janeiro de 2027 é US$ 0,0185 por GB-mês excedente. O Supabase inclui custos potenciais de plano, armazenamento e tráfego. Conferir as franquias e retenção antes de configurar. [R2](https://developers.cloudflare.com/r2/pricing/) · [Supabase](https://supabase.com/pricing)
