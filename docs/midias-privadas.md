# Materiais demonstrativos privados

O Personal vinculado pode abrir **Editar ficha** e enviar um material para a descrição geral e um para cada prescrição já salva. Também é possível pré-visualizar, substituir ou remover esses arquivos. O ADMIN pode supervisionar pela API. Durante uma execução em andamento, o próprio Aluno pode abrir os materiais correspondentes às prescrições da sessão. Remover uma prescrição da ficha preserva sua referência em sessões já iniciadas.

O anexo mostra a versão atual publicada no treino. Substituir ou remover um arquivo atualiza a visualização dos materiais disponíveis, inclusive em sessões em andamento. As séries prescritas e os snapshots de execução continuam independentes desse conteúdo. Os resultados concluídos continuam acessíveis sem anexos de demonstração.

## Formatos e proteção

- JPEG e PNG de até 3 MiB e 12 megapixels. O backend decodifica e regrava os pixels para remover metadados, inclusive EXIF e localização.
- MP4 não fragmentado de até 20 MiB e 60 segundos. O backend confere a estrutura do contêiner, a faixa de vídeo e a duração declarada nos cabeçalhos. O arquivo mantém os metadados do vídeo e depende do suporte do navegador ao codec. Recomenda-se exportar em H.264 com resolução de até 720p. Um serviço de transcodificação e análise de conteúdo fica para avaliação se o armazenamento passar a receber mídia em larga escala.
- O vínculo, perfil e identificador são verificados no backend a cada leitura e escrita. A API entrega o conteúdo autenticado com `Cache-Control: private, no-store`. A PWA continua armazenando em cache apenas a página de fallback offline. O navegador usa um objeto temporário em memória para pré-visualização. O vídeo inteiro é baixado quando o aluno pede para abrir.
- A V9 adiciona os metadados e a fila de remoção. Nenhum arquivo vai ao PostgreSQL. A exclusão física atrasa uma hora para permitir leituras em andamento. Uma reserva durável limpa objetos que ficaram sem vínculo após falha de upload. Uma fila com repetição atende substituições, remoções e exclusões em cascata.
- Os backups precisam abranger o banco e o bucket. Para um ensaio de recuperação, restaure ambos em ambiente isolado e confirme que as chaves da V9 correspondem a arquivos recuperáveis. Arquivos removidos definitivamente exigem recuperação pelo histórico ou por backup do provedor, se contratado.

## Operação e custo

O armazenamento inicia desabilitado. Em testes use `APP_MEDIA_STORAGE=local` e aponte `APP_MEDIA_LOCAL_DIRECTORY` para um diretório descartável, privado e fora de qualquer raiz web. O modo local simula o provedor na suíte HTTP e Chromium. Para habilitar o adaptador Supabase após autorização, crie um bucket **privado**, configure os limites também no provedor e use `APP_MEDIA_STORAGE=supabase`, `APP_MEDIA_SUPABASE_URL`, `APP_MEDIA_SUPABASE_BUCKET` e `APP_MEDIA_SUPABASE_KEY` apenas no backend. A chave secreta deve pertencer a um projeto de armazenamento dedicado ao ambiente. A leitura passa pelo backend para manter a mesma autorização e evitar links reutilizáveis.

| Opção | Avaliação | Referência de custo para planejamento |
|---|---|---|
| Supabase Storage | API HTTP privada, políticas RLS disponíveis para outros clientes e integração direta deste PR. O adaptador usa credencial exclusiva do servidor. | A faixa gratuita anunciada historicamente começa em 1 GB de arquivos e 5 GB de saída sem cache. O plano Pro tem referência de US$ 25/mês, com franquias e excedentes. [Preços](https://supabase.com/pricing) |
| Cloudflare R2 Standard | Bucket privado, políticas por token e API S3. Serve como alternativa para mais volume mediante adaptador S3. O tráfego R2 não tem tarifa de saída. | A faixa gratuita anunciada historicamente inclui 10 GB-mês, 1 milhão de operações classe A e 10 milhões classe B. Armazenamento Standard acima da franquia tem referência de US$ 0,015/GB-mês. [Preços](https://developers.cloudflare.com/r2/pricing/) |

Os valores são estimativas históricas em dólar. Confirme franquias, preços, região, retenção e transferência de dados antes de contratar. O proxy também consome a banda do Northflank. Nenhum serviço externo foi contratado, chamado para envio de arquivos ou configurado para esta etapa.
