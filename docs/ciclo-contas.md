# Ciclo de contas e e-mail

O cadastro administrativo exige nome completo, e-mail, CPF, data de nascimento e perfil. A conta nasce **Aguardando ativação**. O link de primeiro acesso dura 24 horas e pode ser reenviado pelo administrador, substituindo o anterior. A recuperação pública responde com a mesma mensagem para contas desconhecidas, indisponíveis e pedidos já atendidos. O link de recuperação dura 30 minutos. Depois de usado, expirado ou invalidado, qualquer link deixa de funcionar.

O administrador pode editar os dados, desativar ou reativar a conta e definir diretamente uma nova senha para uma conta ativa. O identificador, os vínculos e os treinos são preservados. Apenas alteração de senha e desativação revogam as sessões. A V6 mantém contas legadas ativas com o mesmo hash e permite preencher CPF e nascimento depois. O controle de último administrador ativo está na mesma transação da desativação.

## Dados e segurança

- A V6 adiciona campos de conta, auditoria administrativa, hashes de links e contadores temporários. CPF e nascimento aparecem somente no detalhe de conta do ADMIN. A auditoria guarda operador, conta, ação e hora, sem valores anteriores, senha, CPF ou link.
- Os links levam o token no fragmento da URL, apagado na abertura da página. O banco guarda somente o hash SHA-256 do token de uso único. Os pedidos públicos têm limites transacionais por finalidade e conta, com chaves HMAC sem e-mail legível no banco.
- A unicidade de e-mail para novos dados ignora espaços ao redor e diferenças de maiúsculas, sob bloqueio transacional. A V6 deixa intocados e-mails antigos, inclusive possíveis colisões. Endereços ambíguos continuam acessíveis com o e-mail exato e precisam de revisão administrativa antes de habilitar recuperação.
- A versão de sessão usa o ID já presente nos JWT anteriores. Tokens legados sem versão são tratados como versão zero. A API consulta o estado atual da conta e usa o e-mail atual para autorização, inclusive depois de uma edição cadastral.
- As tabelas de links e auditoria têm FK e índices próprios. A política de retenção das alterações administrativas e de exclusão de dados pessoais deve ser definida pela responsável antes de disponibilizar o serviço. O acesso aos backups deve seguir o mesmo controle dos dados da aplicação.

## Transporte

| Opção | Integração | Condições operacionais |
| --- | --- | --- |
| Resend | API REST integrada, com credencial exclusiva para envio | Verificar domínio remetente, DNS e franquia antes de habilitar. O plano gratuito costuma ser anunciado com 3.000 mensagens/mês e até 100/dia. |
| Brevo | API ou SMTP, exigiria outro adaptador | Verificar autenticação do domínio, limites e retenção. A franquia gratuita costuma ser anunciada com 300 mensagens/dia. |

As franquias são estimativas de dimensionamento. Confirme preços, disponibilidade e condições no dia da contratação. Compare também registros de entrega, região e retenção de dados. [Resend](https://resend.com/pricing) · [Brevo](https://www.brevo.com/pricing/)

O provedor fica desativado por padrão. O login de contas existentes segue disponível. O cadastro e reenvio administrativos informam indisponibilidade enquanto o envio estiver desativado. Apenas após autorização para e-mail real, configure estes valores no backend do ambiente autorizado.

- `APP_CONTAS_EMAIL_PROVEDOR=resend`
- `APP_CONTAS_EMAIL_ORIGEM` com a origem HTTPS do frontend, sem barra no fim
- `APP_CONTAS_EMAIL_REMETENTE` com endereço do domínio validado
- `APP_CONTAS_EMAIL_CHAVE` com a credencial de envio, armazenada como segredo

O envio ocorre após o commit, em uma fila de memória limitada. Uma falha de entrega pode exigir reenvio pelo administrador ou, para recuperação, nova tentativa após a expiração. Após reinício da API a fila anterior não é recuperada. O processo registra apenas a categoria da falha. Nos testes automatizados, `APP_CONTAS_EMAIL_PROVEDOR=simulado` usa exclusivamente um destino loopback efêmero.

## Publicação e recuperação

1. No ambiente autorizado, valide o destino e a versão V5. Confirme o ponto de recuperação do banco e preserve um registro dos totais anteriores de usuários, vínculos, treinos e execuções.
2. Publique o backend antes do frontend para aplicar e verificar a V6. Confira a continuidade do login legado e valide que CPF e nascimento continuam opcionais para contas preexistentes.
3. Confira no frontend o cadastro com convite, a recuperação, o encerramento das sessões após redefinição e a proteção do último administrador. Configure o provedor real apenas após aprovação. Testes automatizados usam somente identidades e o simulador locais.
4. Se precisar reverter, suspenda o cadastro e a gestão de contas enquanto define o plano de recuperação. Uma versão anterior que não conhece a V6 ignora o status e a revogação, portanto reverter somente a imagem pode reabrir acesso a contas desativadas. Teste a recuperação em uma branch isolada e evite sobrescrever dados recentes no banco ativo.
