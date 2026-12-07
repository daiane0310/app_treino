# Instalar o Kady

- **Android.** Abra o endereço HTTPS do Kady no Chrome, abra o menu e escolha **Instalar app** ou **Adicionar à tela inicial**, conforme a versão.
- **iPhone.** Abra o Kady no Safari, toque em **Compartilhar** e depois em **Adicionar à Tela de Início**. A opção depende da versão do sistema.
- Se a instalação estiver indisponível, use o Kady no navegador.

A versão instalada abre em modo standalone. O service worker mantém somente a página estática de indisponibilidade. A aplicação, as respostas da API, as credenciais e os resultados dependem da conexão. Não há fila de gravações offline.

Ao atualizar a página offline, incremente a versão do cache em `frontend/public/sw.js`. O worker aguarda o fechamento das janelas controladas antes de ativar, evitando interromper uma sessão.
