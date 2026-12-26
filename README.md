# Casa API

Backend da casa: compras no cartão e parcelas, contas fixas e lançamentos mensais, renda, faturas,
pessoas/acessos e monitoramento (geração solar, histórico FIPE e saúde do servidor). Consumido pelo front
[`casa`](../casa) e por integrações (Home Assistant).

- **Stack:** Java 25 · Spring Boot 4.1 (Web MVC, Data JPA, Security + OAuth2 Resource Server) · PostgreSQL · MariaDB (histórico do monitoramento e, só leitura, histórico do Home Assistant para a geração solar) · springdoc-openapi (Swagger) · Lombok · Maven
- **Base da API:** `http://<host>:8080/casa-api` (o nginx do front também repassa `/casa-api/` para cá)
- **Documentação interativa:** [`/casa-api/swagger-ui.html`](http://localhost:8080/casa-api/swagger-ui.html) · OpenAPI JSON em `/casa-api/v3/api-docs`

## Sumário

- [Rodando](#rodando)
- [Configuração](#configuração)
- [Banco de dados e migrations](#banco-de-dados-e-migrations)
- [Monitoramento do servidor](#monitoramento-do-servidor)
- [Agenda](#agenda)
- [Crescimento das crianças](#crescimento-das-crianças)
- [Autenticação e permissões](#autenticação-e-permissões)
- [Swagger / OpenAPI](#swagger--openapi)
- [Endpoints](#endpoints)
- [Erros](#erros)
- [Estrutura do código](#estrutura-do-código)
- [Testes](#testes)
- [Notas de desempenho](#notas-de-desempenho)

## Rodando

### Docker (servidor)

```bash
docker compose up -d --build casa-api
```

O `docker-compose.yml` (fora do git) lê as variáveis do `.env` e conecta nas redes `casa-network` (a mesma
do container do front) e `mariadb_default` (do container `mariadb`). Também monta, só leitura, o `/sys` e o
`/etc/hostname` do host e a pasta `/var/lib/casa-monitor` (JSONs gravados pelos timers do host), usados pelo
[monitoramento do servidor](#monitoramento-do-servidor). A API não fala com o Docker: o nome de cada container
na lista de processos vem do `host.json`. A aplicação leva cerca de 25 s para subir; requisições nesse intervalo
recebem 502 do nginx.

As senhas ficam só no `.env`: `MONITOR_DATASOURCE_PASSWORD` e, da geração solar, `HA_DATASOURCE_URL` e
`HA_DATASOURCE_PASSWORD` (gravadas pelo `/root/configurar-casa-ha.sh`) e, dos comandos dos ares, `HA_TOKEN`
(token de longa duração do HA; de preferência de um usuário do HA só para isso, sem ser administrador). A pasta das fotos do Crescimento
(`/opt/crescimento`, no NVMe, montada em `/dados/crescimento`) usa `create_host_path: false`: se a pasta não
existir, o container não sobe, em vez de gravar as fotos no lugar errado. Até 2026-12 ela ficava no HD de mídia
(que entra em repouso e atrasava a primeira foto); a mudança de pasta está em "Mudar a pasta das fotos".

O container roda sem root, com o usuário `casa` (UID 10001). As pastas em que a API grava precisam ser desse
usuário: a das fotos do Crescimento (a do parágrafo acima) e a do log de erros das telas (`/var/log/casa-api`), com
`chown -R 10001:10001 <pasta>`. O resto do que ela lê do host (`/proc`, `/sys`, `/etc/hostname`,
`/var/lib/casa-monitor`) é legível por qualquer usuário. A imagem já traz `/var/log/casa-api` criada com dono `casa`:
sem a pasta montada (e2e, testes locais), o log de erros das telas fica dentro do container e a API sobe normalmente.

### Desenvolvimento local

1. Copie `config/dev-secrets.example.yaml` para `config/dev-secrets.yaml` (fora do git) e preencha
   banco e segredo JWT. O arquivo é lido automaticamente quando existe. Para o primeiro admin, veja abaixo.
2. Primeiro admin (banco novo, sem ninguém com senha): a API não cria admin sozinha. Gere o hash BCrypt da senha
   (por exemplo `htpasswd -bnBC 10 "" 'senha-com-8-ou-mais' | tr -d ':\n'`) e rode no banco, você mesmo:
   `UPDATE public.pessoa SET senha_hash = '<hash>', papel = 'ADMIN', ativo = true WHERE email = '<seu e-mail>';`
   As variáveis `AUTH_ADMIN_EMAIL` e `AUTH_ADMIN_SENHA` não existem mais e podem sair do `.env`.
3. Com o diretório de trabalho na raiz do projeto:
   ```bash
   mvn spring-boot:run
   ```
4. No front (`casa`), aponte `VITE_API_BASE_URL=http://localhost:8080/casa-api/` no `.env.local`.

## Configuração

Todas as opções vêm de variáveis de ambiente (ou do `config/dev-secrets.yaml` em desenvolvimento).

| Variável | Obrigatória | Padrão | Uso |
|---|---|---|---|
| `SPRING_DATASOURCE_URL` | sim | — | JDBC do PostgreSQL, ex.: `jdbc:postgresql://host:5432/casa` |
| `SPRING_DATASOURCE_USERNAME` | sim | — | Usuário do banco |
| `SPRING_DATASOURCE_PASSWORD` | sim | — | Senha do banco |
| `JWT_SECRET` | sim | — | Segredo HS256 dos tokens; **mínimo 32 caracteres** (a API não sobe sem) |
| `JWT_EXPIRACAO_HORAS` | não | `8` | Validade do token |
| `API_KEY` | não | vazio | Chave do cabeçalho `X-API-KEY` para integrações; vazio desliga |
| `CORS_URL` | não | `http://localhost:3000` | Origens permitidas, separadas por vírgula |
| `SWAGGER_ENABLED` | não | `false` | `true` liga o Swagger UI e o `/v3/api-docs` (só no desenvolvimento) |
| `MONITOR_DATASOURCE_URL` | não | `jdbc:mariadb://mariadb:3306/casa_monitor` | JDBC do MariaDB com o histórico do monitoramento |
| `MONITOR_DATASOURCE_USERNAME` / `MONITOR_DATASOURCE_PASSWORD` | sim, para o histórico | `casa_monitor` / — | Usuário e senha desse banco |
| `HA_DATASOURCE_URL` | sim, para a geração solar | vazio | JDBC do banco do histórico (recorder) do Home Assistant, ex.: `jdbc:mariadb://mariadb:3306/homeassistantdb`. A geração solar do dia e do mês é lida de lá (leituras dos últimos 25 dias e estatísticas por hora, guardadas para sempre); os meses antes do HA vêm dos relatórios anuais do inversor importados (`POST /v1/geracao-solar/relatorio-anual`). Vazia, as telas de geração respondem 503 |
| `HA_DATASOURCE_USERNAME` / `HA_DATASOURCE_PASSWORD` | sim, com a URL | — | Usuário só com `SELECT` nas tabelas do recorder (`casa_ha` no compose) e a senha dele |
| `HA_URL` | sim, para os comandos dos ares | vazio | Endereço da API REST do Home Assistant, ex.: `http://host.docker.internal:8123` (o HA roda na rede do host) |
| `HA_TOKEN` | sim, com a URL | vazio | Token de longa duração do HA (Perfil → Segurança). Vazio (ou sem `HA_URL`), `POST /v1/ar-condicionado/comando` responde 503 e o desligamento programado dos ares falha |
| `HA_SENSOR_ENERGIA` / `HA_SENSOR_POTENCIA` | não | `sensor.yedud82017_energia_hoje` / `sensor.yedud82017_potencia_de_saida` | Sensores do inversor: energia do dia (kWh) e potência (W) |
| `HA_SENSOR_ENERGIA_CONFERENCIA` | não | `sensor.phkowalski_total_energia_hoje` | Segundo medidor da energia do dia (kWh), usado só para conferir o primeiro na saúde do sistema solar |
| `MONITOR_HABILITADO` | não | `true` | `false` desliga a coleta (os endpoints ao vivo continuam funcionando) e o desligamento programado dos ares: programar responde 503, cancelar continua valendo |
| `MONITOR_COLETA_CRON` | não | `0 * * * * *` | Quando coletar (cron do Spring, com segundos): a cada minuto |
| `MONITOR_RETENCAO_DIAS` | não | `365` | Amostras mais antigas são apagadas todo dia às 03:15 |
| `MONITOR_SYS_PATH` | não | `/sys` | `/sys` do host (no container, `/host/sys`; sem ele a rede mostra só a do container) |
| `MONITOR_PROC_PATH` | não | `/proc` | `/proc` a ler (o do container já mostra CPU, memória e discos do host) |
| `MONITOR_HOSTNAME_ARQUIVO` | não | `/etc/hostname` | Arquivo com o nome do host (no container, `/host/hostname`) |
| `MONITOR_SMART_ARQUIVO` | não | vazio | JSON com a temperatura dos discos, gravado pelo timer `casa-monitor-smart` (no container, `/host/smart/smart.json`); vazio desliga |
| `MONITOR_HOST_ARQUIVO` | não | vazio | JSON com o status do host, gravado pelo timer `casa-monitor-host` (no container, `/host/smart/host.json`); vazio desliga |
| `MONITOR_PROCESSOS_PROC_PATH` | não | vazio | `/proc` do host para a lista de processos (`GET /v1/servidor/processos`); monte `/proc:/host/proc:ro` no container e use `/host/proc`. Vazio desliga (a rota responde 503) |
| `MONITOR_PROCESSOS_PASSWD_ARQUIVO` | não | vazio | `/etc/passwd` do host, só para mostrar o nome do usuário de cada processo; monte `/etc/passwd:/host/passwd:ro` e use `/host/passwd`. Vazio mostra o número do usuário |
| `MONITOR_DISCOS` | não | `Sistema=/` | Discos a medir, `Nome=caminho` separados por vírgula. No servidor o caminho é o ponto de montagem no host (ex.: `Mídia=/mnt/media`), lido das montagens do `smart.json`; sem esse arquivo, é qualquer arquivo ou pasta dentro do disco, medido localmente |
| `PIHOLE_URL` | não | vazio | Endereço do Pi-hole (versão 6), sem `/api`. No servidor, `http://host.docker.internal` (o Pi-hole roda no host, na porta 80; o container precisa de `extra_hosts: host.docker.internal:host-gateway`). Vazio desliga a aba Pi-hole (as rotas respondem 503) |
| `PIHOLE_SENHA` | com a URL | vazio | Senha de aplicativo do Pi-hole (Settings → Web interface / API → Configure app password), no `.env`. A API entra uma vez, reaproveita a sessão e entra de novo quando ela expira; com a senha recusada, espera 1 minuto antes de tentar de novo |
| `TELEGRAM_TOKEN` | não | vazio | Token do bot do Telegram que manda os alertas da agenda, os do ar-condicionado (no máximo, não desligou, ligado demais) e os da geração solar (sem dados, sem geração, rendendo pouco, medidores discordam), pelo mesmo bot do servidor. Vazio desliga os alertas; a agenda continua funcionando |
| `AGENDA_ALERTAS_CRON` | não | `0 */5 * * * *` | A cada quanto a API procura alertas da agenda para mandar |
| `GOOGLE_CLIENT_ID` · `GOOGLE_CLIENT_SECRET` | não | vazio | Credencial OAuth do tipo **App para computador** de um projeto do Google Cloud com a API do Google Agenda ligada (app publicado em produção, senão o Google corta o acesso a cada 7 dias). Vazias desligam o Google Agenda |
| `GOOGLE_CHAVE_TOKENS` | com o Google | vazio | Chave que cifra o acesso de cada usuário ao Google no banco: 32 bytes em base64 (`openssl rand -base64 32`). Trocar a chave obriga todos a conectar de novo |
| `GOOGLE_REDIRECT_URI` | não | `http://127.0.0.1` | Para onde o Google volta depois de autorizar (o usuário copia o endereço dessa página e cola na tela) |
| `AGENDA_GOOGLE_CRON` | não | `0 */10 * * * *` | A cada quanto sincroniza com o Google |

## Banco de dados e migrations

PostgreSQL, com `ddl-auto: none` — o Hibernate não cria nem altera tabelas. Os scripts ficam em
`src/main/resources/db/<pasta>` (`migration`, `crescimento`, `passagens`, `precos`) e são aplicados pelo **Flyway**,
num comando que o usuário roda (a API não roda migrations ao subir; veja "Aplicar as migrations" abaixo):

| Script | O que faz |
|---|---|
| `V1__contas_e_renda.sql` | Tabelas de contas, lançamentos e renda mensal |
| `V2__pagamentos.sql` | Baixa manual de lançamentos e faturas pagas |
| `V3__login.sql` | Senha, papel e ativo em `pessoa` (login por pessoa) |
| `V4__indices_compras.sql` | Índices de `compra_parcela` (compra e data) e de `compra` (pessoa) |
| `V5__remove_funcao_remove_zeros_esquerda.sql` | Remove a função SQL que os filtros antigos usavam |
| `V6__compras_consistencia.sql` | Compras consistentes: cartão com chave para `tipo_lancamento` (recuperado pelo nome quando faltava) e obrigatório nas compras novas; nome da pessoa único; `pessoa_id` obrigatório, preenchido pelo nome (um gatilho cobre a versão antiga da API até o deploy); parcela única por número, a partir de 1, apagada junto com a compra. **Antes** do deploy que passa a usar `pessoa_id` |
| `V7__compras_cartao_validado.sql` | Confirma o cartão obrigatório nas compras antigas. Só depois de escolher, pela tela de edição, o cartão das compras que ficaram sem cartão após a V6; antes disso falha sem mudar nada |
| `V8__compras_sem_nome_da_pessoa.sql` | Apaga `compra.nm_pessoa_compra`, o gatilho que a preenchia e o índice dela: a compra guarda só `pessoa_id` e o nome vem do cadastro da pessoa. **Depois** do deploy que passa a usar `pessoa_id` |
| `V9__regras_de_consistencia.sql` | Regras no banco: competência no dia 1 (renda, fatura, conta e lançamento), lançamento pago se e só se tiver data de pagamento, número da parcela a partir de 1, cor da categoria em `#RRGGBB`, `ativo` da categoria obrigatório e `id` do carro único. Só acrescenta regras que os dados e a API já cumprem: roda a qualquer momento, sem deploy |
| `V10__indices.sql` | Índices sem travar a escrita (`CONCURRENTLY`, por isso fora de transação): `geracao(data)`, que é lida por período, e as chaves `compra.cartao_id` e `conta.categoria_id`; apaga os repetidos `idx_categorias_nome` (coberto pelo único do nome), `idx_categorias_ativo` e `pessoa_email_key` (coberto por `uq_pessoa_email`). Roda a qualquer momento, sem deploy; se avisar índice inválido, apague-o com `DROP INDEX CONCURRENTLY` e rode de novo |
| `V11__arquivo.sql` | Move para o schema `arquivo`, sem apagar nada, as tabelas que nenhum programa usa (`transacao`, `lista_compra`, `rastreamento`, `rastreamento_detalhe`, `geracao_mensal`, `financa.banco`, `financa.cartao`, `investimento.tb_carteira`, `investimento.tb_investimento_renda_fixa`) e apaga os schemas `financa` e `investimento` se ficarem vazios. Roda a qualquer momento, sem deploy. Para voltar uma tabela: `ALTER TABLE arquivo.<tabela> SET SCHEMA <schema de antes>;` (e `CREATE SCHEMA` antes, se for `financa` ou `investimento`) |
| `V12__compras_nome_do_cartao_opcional.sql` | `compra.nm_cartao` passa a aceitar vazio: a versão nova da API não grava mais o nome do cartão na compra. **Antes** do deploy que passa a ler o nome do cadastro do cartão |
| `V13__compras_sem_nome_do_cartao.sql` | Apaga `compra.nm_cartao`, sem volta: o nome do cartão vem sempre de `tipo_lancamento`. **Depois** desse deploy, e só quando a seção "Antes da V13" do `banco/diagnostico.sql` der 0 (uma compra com nome diferente está no cartão errado ou é de um cartão renomeado; corrija o cartão pela tela ou aceite o nome do cadastro) |
| `V14__categoria_em_uso_nao_sai.sql` | Regra única para categorias: não dá para excluir uma categoria usada por compra ou conta (`ON DELETE RESTRICT` nas duas chaves). Antes, excluir apagava a categoria das compras sem aviso e era recusado nas contas. Roda a qualquer momento, sem deploy (a API não exclui categorias) |
| `V15__carro_mes_e_valor.sql` | `monitoramento.carro` ganha `mes` (date), calculada pelo banco a partir de `mes_referencia` (`MM/AAAA`), e `valor` passa a `numeric(12,2)`. O n8n continua gravando igual. **Antes** do deploy que ordena o histórico por `mes` |
| `V16__usuario_da_api.sql` | Cria o usuário `casa_app` da API (só leitura e gravação nas tabelas que ela usa, com limites de tempo) e as permissões das tabelas futuras. **Antes** do deploy que passa a API para `casa_app`; a senha é definida à parte (seção "Usuário da API e operação do banco") |
| `V17__nomes_das_colunas.sql` | Padroniza os nomes das colunas (sem prefixo de tipo, instantes em `criado_em`/`atualizado_em`, em português): `compra` (`produto`, `valor`, `data_compra`, `numero_parcelas`, `criado_em`), `compra_parcela` (`numero`, `valor`, `data`), `categorias` (`criado_em`, `atualizado_em`), `conta` (`criado_em`), `crescimento.foto` (`criado_em`) e `passagens.alerta` (`criado_em`). Só a versão nova da API e do robo-passagens entendem os nomes novos: **com a API e o robô parados**, logo antes do deploy dos dois |
| `V18__remove_geracao_solar.sql` | Apaga, sem volta, `geracao` e `geracao_diaria` (as leituras que o Node-RED gravava): a geração solar passa a ser lida do histórico do Home Assistant. `arquivo.geracao_mensal` fica. **Depois** do deploy que lê do Home Assistant, com backup antes |
| `V19__veiculo_monitorado.sql` | Cria `monitoramento.veiculo` (carros cadastrados na tela Carros: código FIPE, ano-modelo, dados da FIPE e ficha técnica preenchida à mão) e dá ao `casa_app` leitura e gravação nela e `INSERT` em `monitoramento.carro`, onde a API passa a gravar o valor FIPE do mês (no lugar do n8n). Em `monitoramento.carro` acrescenta `ano_modelo` (as linhas antigas do n8n ficam sem e valem pelo `ano`) e troca a unicidade de código + mês para código + ano-modelo + mês (a chave primária passa a ser o `id`). **Antes** do deploy da tela Carros; antes de aplicar, desligue a coleta FIPE do n8n (se ainda existir): ela grava sem `ano_modelo` e com `ON CONFLICT (codigo_veiculo, mes_referencia)`, que deixa de existir |
| `V20__parcelas_antecipadas.sql` | `conta.parcelas_antecipadas`: quantas das últimas parcelas de um financiamento foram pagas antes do vencimento (a conta passa a terminar antes). Só acrescenta a coluna, com 0 nas contas que já existem: **antes** do deploy da API que permite antecipar parcelas |
| `V21__geracao_solar_mensal.sql` | Cria `geracao_solar_mensal` (produção de cada mês, em kWh, vinda dos relatórios anuais do inversor importados pela API) e dá ao `casa_app` leitura e gravação nela. Só acrescenta: **antes** do deploy da API que importa os relatórios |
| `V22__pessoa_renda.sql` | Acrescenta `pessoa.renda` (renda líquida do cadastro, opcional e maior que zero), usada como base da renda na Gestão financeira quando o mês não tem valor próprio. Só acrescenta: **antes** do deploy da API |
| `V23__orcamento_cartao.sql` | Acrescenta `pessoa.orcamento_cartao` (orçamento mensal do cartão no cadastro, opcional e maior que zero) e cria `orcamento_cartao_mensal` (valor próprio de um mês na Gestão de Cartão, que vale para os seguintes; zero = volta a usar o do cadastro), com `GRANT` para o `casa_app`. Só acrescenta: **antes** do deploy da API |
| `V24__agenda.sql` | Agenda de cada usuário: acrescenta `pessoa.telegram_chat_id` e `tipo_lancamento.dia_vencimento` (dia de vencimento da fatura do cartão, 1 a 31) e cria `compromisso` (compromissos marcados, com o alerta escolhido) e `agenda_alerta_enviado` (cada alerta do Telegram sai uma vez só), com `GRANT` para o `casa_app`. Só acrescenta: **antes** do deploy da API. Foi refeita (o dia de vencimento saiu da pessoa e foi para o cartão) antes de ser aplicada em qualquer banco: a primeira versão, do commit 3153656, nunca rodou |
| `V25__compra_categoria_obrigatoria.sql` | Categoria obrigatória na compra: cria a categoria `Outros` (se não existir), põe essa categoria nas compras que estão sem e torna `compra.categoria_id` obrigatória (`NOT NULL`). Rodar logo antes do deploy da API: a API antiga ainda aceita compra sem categoria e, depois desta migration, essa compra é recusada pelo banco |
| `V26__agenda_google.sql` | Google Agenda: cria `google_conta` (acesso de cada usuário, cifrado), `google_evento` (eventos trazidos do Google e feriados) e `google_item_enviado` (itens da casa já mandados para a agenda "Casa" no Google), com `GRANT` para o `casa_app`. Só acrescenta: **antes** do deploy da API |
| `V27__fatura_do_cartao_paga.sql` | Cria `cartao_fatura_paga` (fatura de cada cartão marcada como paga num mês, com a data do pagamento), com `GRANT` para o `casa_app`, e marca como pagas as faturas dos meses anteriores ao mês em que roda (data do pagamento = dia do vencimento do cartão, ou dia 1 se o cartão não tiver vencimento). Só acrescenta: **antes** do deploy da API |
| `V28__compromisso_periodo.sql` | Acrescenta `compromisso.data_fim` (opcional: compromisso de vários dias, como férias, do dia `data` até `data_fim`), com o CHECK de que o fim vem depois do início. Só acrescenta: **antes** do deploy da API |
| `V29__compromisso_repeticao.sql` | Acrescenta `compromisso.repeticao` (`NAO`, `SEMANAL`, `MENSAL` ou `ANUAL`; padrão `NAO`) e `compromisso.repetir_ate` (opcional: última data em que o compromisso se repete), com os CHECKs dos valores, de que repetição não vale para período (`data_fim`) e de que `repetir_ate` não vem antes de `data`. Só acrescenta: **antes** do deploy da API |
| `V30__pessoa_tarifa_energia.sql` | Acrescenta `pessoa.tarifa_energia` (R$ por kWh da conta de luz, opcional e maior que zero), usada no Início para calcular a economia da energia solar em qualquer aparelho. Só acrescenta: **antes** do deploy da API |
| `V31__compra_quem_cadastrou.sql` | Acrescenta `compra.cadastrada_por_id` (quem cadastrou, FK para `pessoa`, nula nas compras antigas) e `compra.divisao_id` (as partes de uma compra dividida entre pessoas), com índices. Quem cadastrou uma compra dividida pode editar as partes e apagar a divisão inteira; quem recebeu uma parte vê quem a lançou. Só acrescenta: **antes** do deploy da API |
| `V32__limite_de_parcelas.sql` | Limite de parcelas no banco: compra com no máximo 120 parcelas (`ck_compra_numero_parcelas_maximo`) e conta parcelada com no máximo 600 (`ck_conta_total_parcelas_maximo`), as mesmas regras que a API passa a conferir. Só acrescenta regras: roda a qualquer momento, antes ou depois do deploy. Se recusar, há uma compra ou conta acima do limite: corrija pela tela e rode de novo |
| `V33__cartao_nome_unico.sql` | Nome do cartão (`tipo_lancamento.nome`) único, sem diferença de maiúsculas nem espaços nas pontas (`uq_tipo_lancamento_nome`, criado com `CONCURRENTLY`, fora de transação). Antes só a API conferia, e dois cadastros ao mesmo tempo podiam repetir o nome. Roda a qualquer momento, sem deploy. Se falhar por nome repetido (`could not create unique index` ou o aviso de índice inválido), renomeie ou junte os cartões pela tela e rode `migrar` de novo: o script já apaga o índice que ficou pela metade. Se o Flyway disser `Detected failed migration`, rode `migrar repair` antes |
| `V34__fatura_paga_por_cartao.sql` | Fatura paga passa a ter uma marcação só, por cartão e mês (`cartao_fatura_paga`). Copia para ela o que estava marcado por pessoa (`fatura_paga`), em todo cartão em que a pessoa tinha parcela naquele mês, com a mesma data do pagamento (a mais antiga, se duas pessoas marcaram). Não muda o que já estava marcado no cartão. **Antes** do deploy da API. `fatura_paga` fica sem uso, para permitir voltar a versão |
| `V35__fatura_pelo_fechamento.sql` | Fatura calculada pelo fechamento do cartão: acrescenta `tipo_lancamento.dia_fechamento` (1 a 31, opcional) e `compra.primeira_fatura` (dia 1 do mês da fatura da 1ª parcela), preenchida nas compras existentes com o mês da parcela 1 já gravada. Não altera nenhuma parcela. **Antes** do deploy da API |
| `V36__categoria_grupo_orcamento.sql` | Classificação da categoria na regra 50/30/20: acrescenta `categorias.grupo_orcamento` (`ESSENCIAL` ou `ESTILO_DE_VIDA`; vazio = sem classificação). Só acrescenta: **antes** do deploy da API |
| `V37__cuidados_do_veiculo.sql` | Cuidados e quilometragem dos carros: cria `monitoramento.veiculo_cuidado` (IPVA, licenciamento, seguro, revisão ou outro, com a próxima data e, na revisão, a próxima quilometragem) e `monitoramento.veiculo_quilometragem` (um registro por atualização), apagadas junto com o carro. A quilometragem da ficha vira o primeiro registro, sem data; a coluna `veiculo.quilometragem` fica sem uso. Só acrescenta: **antes** do deploy da API |
| `V38__gastos_dos_cuidados.sql` | Gastos dos cuidados e manual do carro: cria `monitoramento.veiculo_cuidado_feito` (uma linha por vez em que o cuidado foi feito, com a data e o valor opcional), apagada junto com o cuidado, e copia o `feito_em` de cada cuidado sem valor; a coluna `veiculo_cuidado.feito_em` fica sem uso. Acrescenta `veiculo.manual_url` (link do manual, só http ou https). Só acrescenta: **antes** do deploy da API |
| `V39__sistema_solar.sql` | Retorno do sistema solar: cria `public.sistema_solar`, uma linha só (`id = 1`) com o custo do sistema (maior que zero) e a data da instalação, os dois opcionais. Só acrescenta: **antes** do deploy da API |
| `V40__compromisso_data_pulada.sql` | Pular uma data do que se repete na Agenda: cria `public.compromisso_data_pulada` (o compromisso e a data pulada), apagada junto com o compromisso. Só acrescenta: **antes** do deploy da API |
| `V41__versao_da_sessao.sql` | Trocar a senha encerra as sessões abertas: `pessoa.versao_sessao`, que sobe a cada senha nova e vai no token. Só acrescenta: **antes** do deploy da API |
| `db/crescimento/V1__estrutura.sql` | Schema `crescimento` do módulo de crescimento das crianças (pasta própria, ver abaixo) |
| `db/crescimento/V2__diario_e_album.sql` | Diário e álbum do módulo crescimento (`registro`, fotos ligadas a registros) |
| `db/crescimento/V3__marcos_e_vacinas.sql` | Marcos atingidos e vacinas aplicadas do módulo crescimento |
| `db/crescimento/V6__exames.sql` | Exames da criança (PDF ou imagem) |
| `db/crescimento/V7__remove_ia.sql` | Apaga as tabelas `resumo_mes` e `pergunta_ia` (V4 e V5, removidas) |
| `db/crescimento/V8__indices.sql` | Índices das chaves do crescimento sem travar a escrita: `crianca.foto_id`, `foto.familia_id` e `registro.medicao_id`. Roda a qualquer momento, sem deploy |
| `db/crescimento/V9__retorno_realizado.sql` | `registro.retorno_realizado`: a consulta de retorno marcada como realizada sai do aviso da próxima consulta e da agenda. Sem uso desde a `V10`, que só a lê para não copiar o que já foi feito. Antes do deploy |
| `db/crescimento/V10__consultas.sql` | `consulta_marcada` (consultas marcadas, com hora, ligadas ao registro do diário quando acontecem) e `pergunta_consulta` (perguntas para levar à consulta). Copia os retornos em aberto do diário, de 60 dias atrás em diante. Antes do deploy |
| `db/crescimento/V11__marco_sem_data.sql` | `marco_atingido.atingido_em` passa a ser opcional: "Já fazia tudo desta fase" marca os marcos de uma fase passada sem inventar a data. Antes do deploy |
| `db/passagens/V1__estrutura.sql` | Schema `passagens`: estado do robô, preços buscados e alertas (sem ele, `/v1/passagens` responde 503) |
| `db/passagens/V2__rotas_pelo_casa.sql` | Tabela `passagens.rota`: as rotas passam a ser cadastradas pela aba Passagens (o robô só lê) |
| `db/passagens/V3__preco_confiavel.sql` | `rota.precos_desde`: a partir de quando os preços valem na tela para a configuração atual da rota (vazio = todos). **Antes** do deploy da API |
| `db/passagens/V4__compras.sql` | Tabela `passagens.compra`: as passagens compradas ("Comprei"), com o valor pago, a média da época e o compromisso criado na Agenda. Fica guardada mesmo se a rota for removida. **Antes** do deploy da API |
| `db/precos/V1__estrutura.sql` | Schema `precos` do robô de preços: produtos cadastrados pela aba Preços (o robô só lê), preços buscados, alertas, estado do robô (último alerta e falhas por produto) e a última rodada. Cria o usuário `robo_precos` (só o que o robô usa) e dá ao `casa_app` leitura e gravação no schema. **Antes** do deploy da API com a aba Preços e do robo-precos lendo do Postgres; a senha do `robo_precos` é definida à parte |
| `db/precos/V2__compras.sql` | Tabela `precos.compra`: os produtos comprados ("Comprei"), com o valor pago, a média da época e o último dia da vigia. Fica guardada mesmo se o produto for excluído. **Antes** do deploy da API |

### Aplicar as migrations (Flyway)

O serviço `migrar` do `docker-compose.yml` (imagem oficial do Flyway, perfil `migrar`, não sobe com o
`docker compose up`) roda `config/flyway/migrar.sh`: cada pasta de `db/` tem o próprio histórico
(`public.flyway_migration`, `flyway_crescimento`, `flyway_passagens`, `flyway_precos`) e é aplicada nessa ordem. Ele
entra na rede do container do PostgreSQL e conecta como `postgres` em `localhost`, como o comando manual de antes; se o
banco pedir senha, passe `FLYWAY_PASSWORD=...` na frente do comando. A API continua com o `casa_app`, que não muda a
estrutura.

```bash
cd /opt/projetos/casa-api
docker compose run --rm migrar info       # o que já foi aplicado e o que falta
docker compose run --rm migrar repair     # depois de uma migration que falhou: tira a falha do histórico
docker compose run --rm migrar            # aplica o que falta (antes ou depois do deploy, conforme a tabela acima)
```

**Uma vez só, na troca para o Flyway** (o banco já tinha tudo aplicado à mão): `docker compose run --rm migrar baseline`
marca cada pasta como aplicada até a versão em que estava (`migration` 19, `crescimento` 8, `passagens` 2, `precos` 1,
lista em `migrar.sh`); depois, `docker compose run --rm migrar` aplica o que veio depois (a V20).

O `docker-compose.yml` fica fora do Git (`.gitignore`): o serviço `migrar` precisa estar na cópia do servidor.
Pasta nova de `db/` (entra em `PASTAS` do `migrar.sh`): como o schema `public` já tem tabelas, antes do primeiro
`migrate` ela precisa de `baseline` com a versão 0 (`PASTAS="<pasta>:0" docker compose run --rm migrar baseline`), senão
o Flyway recusa o schema sem histórico.

Regras dos scripts (o `MigrationsTest` confere):
- Sem `BEGIN`/`COMMIT`: o Flyway roda cada script numa transação e, se der erro, desfaz o script inteiro e para.
  `SET LOCAL lock_timeout = '5s'` no começo continua valendo para a transação do script.
- Script com `CONCURRENTLY` não roda em transação: tem ao lado um `<script>.sql.conf` com `executeInTransaction=false`.
- Continuam podendo ser reaplicados (`IF [NOT] EXISTS`).
- **Script já aplicado não muda**: o Flyway guarda o checksum e recusa rodar se o arquivo mudou. Correção vai num
  script novo.
- Uma pasta nova de `db/` entra na lista `PASTAS` de `migrar.sh`.

### Diagnóstico do banco

`banco/diagnostico.sql` roda numa transação só de leitura e desfeita no fim (`ROLLBACK`). Mostra só quantidades e
estatísticas, nunca linhas com dados: inconsistências (cartão, pessoa e parcelas das compras, competências fora do
dia 1, pagamentos sem data, família das fotos e exames), linhas das tabelas sem uso, tamanho e forma de leitura das
tabelas, uso dos índices e a configuração do PostgreSQL. É a base da refatoração do banco. O e2e roda o script contra
a estrutura para garantir que ele continua funcionando.

```bash
docker exec -i postgresql18-postgresql18-1 psql -U postgres -d casa < banco/diagnostico.sql
```

### Usuário da API e operação do banco

A API conecta como `casa_app` (V16), não como `postgres`: só lê e grava as tabelas de `public`, `crescimento`,
`passagens` e `precos` (este pelo `db/precos/V1`), só lê `monitoramento` (fora a `veiculo` e os cuidados e quilometragens dela, que grava, e a `carro`, onde só insere: V19 e V37), não altera a estrutura e não vê o schema `arquivo`. As migrations continuam
rodando como `postgres`; as tabelas criadas por elas já recebem as permissões do `casa_app` (`ALTER DEFAULT
PRIVILEGES`). O usuário tem limites próprios: 30 s por consulta, 10 s esperando lock e 60 s parado dentro de uma
transação. A senha não fica no repositório: é definida no banco e vai em `SPRING_DATASOURCE_PASSWORD` no `.env`.

Configuração do servidor PostgreSQL (não é migration do banco `casa`; roda uma vez):
- `banco/operacao-1-configuracao.sql`: registra no log as consultas acima de 500 ms e as esperas por lock, **sem os
  valores** das consultas (`log_parameter_max_length = 0`), e prepara o `pg_stat_statements`. Exige reiniciar o
  PostgreSQL (alguns segundos fora do ar).
- `banco/operacao-2-estatisticas.sql`: depois de reiniciar, cria a extensão `pg_stat_statements`.
- `banco/consultas-mais-lentas.sql`: só leitura; as 15 consultas que mais tempo gastaram, com o texto normalizado
  (os valores viram `$1`, `$2`...).

## Monitoramento do servidor

A cada minuto a API lê as métricas direto do kernel e grava uma amostra no **MariaDB** (banco
`casa_monitor`), sem depender de outro serviço:

| Métrica | Fonte |
|---|---|
| CPU total, por núcleo e iowait | `/proc/stat` (diferença entre duas leituras) e `/sys/devices/system/cpu/*/cpufreq` |
| Memória e swap | `/proc/meminfo` (usada = total − disponível, sem cache) |
| Carga e processos | `/proc/loadavg` · tempo ligado em `/proc/uptime` |
| Temperaturas | `/sys/class/thermal/thermal_zone*` |
| Rede | `/sys/class/net/*/statistics`, só interfaces físicas (sem `lo`, bridges, `veth` e VPN) |
| Leitura/escrita de disco | `/proc/diskstats`, só discos inteiros (sem partições, `zram` e `loop`) |
| Espaço em disco | montagens do host no `smart.json` (pontos de `MONITOR_DISCOS`); um disco que não está montado sai em `discosForaDoAr`. Sem as montagens (arquivo com mais de 5 minutos), `discosConferidos` vem falso e nenhum disco é dado como fora |
| Temperatura dos discos | SMART, lido no host pelo timer `casa-monitor-smart` (veja abaixo) |
| Pressão (PSI) | `/proc/pressure/{cpu,memory,io}`, média de 10 s |
| GPU | `/sys/class/devfreq/*gpu*/load` |
| Limite da CPU (calor) | `scaling_max_freq` ÷ `cpuinfo_max_freq` de cada policy do cpufreq |
| Latência e ocupação dos discos | `/proc/diskstats` (tempo por operação e tempo com I/O em andamento) |
| Erros de rede | `rx/tx_errors` e `rx/tx_dropped` das interfaces físicas |
| Status do host | backup, serviços, montagens, alertas, kernel, atualizações, internet, SSH, NPU e Docker, pelo timer `casa-monitor-host` (veja abaixo) |

- **Tabelas** (criadas pela própria API na subida, com `CREATE TABLE IF NOT EXISTS`):
  `amostra_servidor` (uma linha por minuto, com as médias do minuto) e `amostra_disco` (espaço e
  temperatura de cada disco, a cada 5 minutos). A retenção padrão é de 365 dias. A antiga `amostra_container`
  (histórico dos containers, removido) é apagada pela API na subida, com `DROP TABLE IF EXISTS`.
- **Temperatura dos discos:** ler SMART exige root e acesso direto aos discos, que a API não tem. Quem lê é
  o host: o script `config/smart/casa-monitor-smart.sh`, rodado a cada minuto (segundo 40) pelo timer
  `casa-monitor-smart.timer`, grava `/var/lib/casa-monitor/smart.json` com modelo, tipo, temperatura e os
  `major:minor` de cada disco e partição, mais as montagens do host (ponto, `major:minor` e espaço, do
  `findmnt`). A API lê esse arquivo (montado só-leitura), acha cada ponto de `MONITOR_DISCOS` nas montagens e
  liga ao disco pelo `major:minor`. Tudo vem do host no mesmo instante, então não depende de `sda`/`sdb` (que
  mudam quando a dock USB cai e volta) nem de bind mounts dos discos no container, que ficariam presos ao
  sistema de arquivos de quando o container subiu. Discos em repouso não são acordados (`smartctl -n standby`); leituras com mais de 5 minutos
  são ignoradas. O espaço e a temperatura vão para `amostra_disco` a cada 5 minutos.
  Para instalar ou atualizar no host:
  ```bash
  # readlink -f: no servidor, /usr/local/sbin/casa-monitor-* são links para /usr/local/scripts; instalar por cima
  # do link o trocaria por um arquivo que o timer não roda
  sudo install -m 755 config/smart/casa-monitor-smart.sh "$(readlink -f /usr/local/sbin/casa-monitor-smart)"
  sudo install -m 644 config/smart/casa-monitor-smart.{service,timer} /etc/systemd/system/
  sudo systemctl daemon-reload && sudo systemctl enable --now casa-monitor-smart.timer
  ```
- **Status do host:** o que só o host enxerga (backup restic, timers e serviços do systemd, montagens, alertas do
  `monitorar-servidor`, erros do kernel, apt, imagens desatualizadas, ping/DNS/Tailscale, logins SSH, NPU, reinícios
  e espaço do Docker) é lido pelo script `config/host/casa-monitor-host.sh`, a cada minuto (segundo 50), e gravado em
  `/var/lib/casa-monitor/host.json` (mesma pasta do SMART, já montada). Só lê; partes caras ficam em cache: apt e
  `docker system df` por 1 h, imagens desatualizadas por 6 h. Os pacotes pendentes não incluem os adiados por fase
  ("phased updates", que o `apt upgrade` ainda não instala). As imagens desatualizadas são as que algum container usa e
  cujo digest local difere do registro (`docker buildx imagetools inspect`, até 10 s por imagem, parando no primeiro
  erro); imagens construídas aqui ficam de fora. Se o registro não responde, vale o resultado anterior, a nova
  tentativa fica para 1 h depois e o JSON traz `imagensErro`; `imagensVerificadasEm` é a última verificação boa. A API repassa o JSON em `GET /v1/servidor/host` e a cada minuto grava `amostra_host`
  (internet, DNS, Tailscale, NPU, alertas, serviços, backup...) e os eventos novos em `evento_host`
  (`GET /v1/servidor/eventos`): logins SSH, backups, alertas novos/resolvidos, serviços que falharam, discos
  desmontados, quedas de internet (2 minutos seguidos), containers que reiniciaram, linhas de erro do kernel e boots.
  Eventos têm chave única: reler o arquivo ou reiniciar a API não duplica. Para instalar ou atualizar no host:
  ```bash
  sudo install -m 755 config/host/casa-monitor-host.sh "$(readlink -f /usr/local/sbin/casa-monitor-host)"
  sudo install -m 644 config/host/casa-monitor-host.{service,timer} /etc/systemd/system/
  sudo systemctl daemon-reload && sudo systemctl enable --now casa-monitor-host.timer
  ```
- **Internet (aba Internet):** dois timers no host gravam na mesma pasta `/var/lib/casa-monitor`.
  `casa-monitor-internet` roda a cada minuto (segundo 20) e grava `internet.json`: ping (média, jitter e perda) ao
  roteador, ao provedor, à Cloudflare e ao Google, tempo de DNS (Pi-hole e públicos), IP público e Pi-hole.
  `casa-monitor-velocidade` roda a cada 4 horas e grava `velocidade.json` com o teste de velocidade da Cloudflare
  (~250 MB por teste; cada medição tem prazo de 30 s) e os 60 últimos testes. A API lê os dois a cada minuto
  (segundo 40), grava `amostra_internet` e `teste_velocidade` (só quando chega um teste novo) e gera eventos: IP
  público que mudou, perda de pacotes por 3 minutos seguidos (e o fim dela, com duração e pico), teste que falhou e
  download abaixo da metade da mediana dos últimos testes. Para instalar ou atualizar no host:
  ```bash
  sudo install -m 755 config/internet/casa-monitor-internet.py "$(readlink -f /usr/local/sbin/casa-monitor-internet)"
  sudo install -m 755 config/internet/casa-monitor-velocidade.py "$(readlink -f /usr/local/sbin/casa-monitor-velocidade)"
  sudo install -m 644 config/internet/casa-monitor-{internet,velocidade}.{service,timer} /etc/systemd/system/
  sudo systemctl daemon-reload
  sudo systemctl enable --now casa-monitor-internet.timer casa-monitor-velocidade.timer
  sudo systemctl start casa-monitor-velocidade   # primeiro teste na hora, sem esperar 4 h
  ```
- **Acesso ao Docker:** a API **não** fala com o Docker (nem `docker.sock`, nem proxy). O que ela mostra do Docker
  (reinícios, espaço e o nome de cada container na lista de processos, pelo ID) vem do `host.json`, que o
  `casa-monitor-host` grava rodando `docker inspect` no host. Um container novo aparece com o ID curto até a
  próxima leitura do timer (até 1 minuto).

  Para quem ainda tem o antigo `casa-docker-proxy` (até a versão 6.0.0), a migração no servidor é:
  ```bash
  # 1. antes do deploy: o script novo grava o id de cada container no host.json
  sudo install -m 755 config/host/casa-monitor-host.sh "$(readlink -f /usr/local/sbin/casa-monitor-host)"
  # 2. no docker-compose.yml (fora do git): tirar o serviço casa-docker-proxy, a rede docker-proxy,
  #    o depends_on e o MONITOR_DOCKER_URL do casa-api (e do .env, se estiver lá)
  # 3. deploy da API e remoção do proxy que sobrou
  docker compose up -d --build --remove-orphans casa-api
  docker network rm casa-docker-proxy 2>/dev/null || true
  ```
- **Falhas:** se o MariaDB ou a leitura do sistema falhar, a coleta só registra um aviso no log e tenta
  de novo no minuto seguinte. A API sobe mesmo com o MariaDB fora do ar; o histórico responde 503.
- **Banco e usuário** (já criados no servidor; para recriar, pelo socket do container `mariadb`):
  ```bash
  docker exec -i mariadb mariadb -uroot <<'SQL'
  CREATE DATABASE IF NOT EXISTS casa_monitor CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
  CREATE USER IF NOT EXISTS 'casa_monitor'@'%' IDENTIFIED BY '<senha>';
  GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, DROP ON casa_monitor.* TO 'casa_monitor'@'%';
  SQL
  ```
  A senha vai em `MONITOR_DATASOURCE_PASSWORD` no `.env`.

## Agenda

Cada usuário tem a própria agenda (`/v1/agenda`, só os dados do usuário logado). Além dos compromissos que ele marca,
ela traz sozinha:

- os vencimentos das **contas** dele (Gestão Financeira), com valor; as pagas aparecem como concluídas;
- a **fatura de cada cartão** no dia de vencimento do cadastro do cartão (`/v1/cartoes`; soma das parcelas dele no mês nesse cartão; paga = fatura do cartão marcada no mês, em Finanças ou na Gestão de Cartão). Cartão sem dia de vencimento não entra;
- as **consultas marcadas** (com a hora; as que já têm registro no diário aparecem como concluídas), as **vacinas** pela data prevista e os **mêsversários** das crianças
  das famílias de que ele participa no Crescimento;
- só para `ADMIN`, os **cuidados dos carros** (IPVA, seguro, revisão...) pela próxima data.

**Pular uma data:** no compromisso que se repete, dá para tirar uma data só; ela some da agenda, dos alertas e da agenda
"Casa" do Google, e as outras continuam. Mudar a primeira data ou a repetição traz as puladas de volta; mudar o título, a
hora ou o fim, não. Pular a última data que resta exclui o compromisso, e um fim que deixe só datas puladas é recusado.

**Alertas no Telegram:** cada usuário informa o id do próprio chat (e manda `/start` ao bot); com `TELEGRAM_TOKEN`
configurado, a API procura alertas a cada 5 minutos (`AlertasDaAgenda`). O compromisso avisa conforme o alerta
escolhido; contas, fatura e consultas avisam na véspera (19h) e no dia (8h; consulta antes das 9h, 1 h antes); vacinas, 7 dias antes e no dia (8h); mêsversários, no dia. Os
cuidados dos carros avisam os administradores 30 dias antes, 7 dias antes e no dia (8h), e a revisão também quando está
perto pela quilometragem e quando passa dela (`AvisosDoCuidado`); a placa e a quilometragem não vão. O
compromisso com hora antes das 9h e alerta "no dia" avisa 1 h antes dele. Se o momento do alerta já tinha passado quando
o compromisso foi marcado ou alterado, vale o próximo possível: no dia (8h), 1 h antes ou na hora. Cada
alerta sai uma vez só (`agenda_alerta_enviado`, guardado por 60 dias; os da quilometragem dos carros não são apagados, porque a revisão pode ficar aberta por mais tempo, e só voltam a sair se a quilometragem for corrigida ou a previsão se afastar e a revisão chegar perto de novo); mudar a data ou a hora do compromisso manda de
novo. Compromisso feito volta a abrir quando a data, a hora ou o último dia muda e o novo horário ainda está à frente; ele
avisa de novo se o alerta ainda estiver por vir. Alerta com mais de 10 min de atraso (API fora do ar) sai com o texto do momento do envio ("Hoje" ou "Já passou ... (aviso atrasado)"); com mais de 6 h, não é mandado. As mensagens levam o título, a hora, o
local e o valor das contas, e o primeiro nome da criança; a observação do compromisso não vai.

**Google Agenda:** cada usuário conecta a própria conta (engrenagem da Agenda). Como o servidor não é acessível de
fora, o login usa o fluxo de app de computador: depois de autorizar, o Google abre uma página de erro em `127.0.0.1`, e o
usuário cola o endereço dela na tela (PKCE e `state` conferidos). O acesso fica cifrado (AES-GCM, `GOOGLE_CHAVE_TOKENS`)
em `google_conta`. A cada 10 minutos (`SincronizacaoGoogle`), de 31 dias atrás a 366 à frente:

- **do Google para a casa:** os eventos das agendas visíveis do usuário (menos a "Casa") e os feriados (a agenda de
  feriados dele ou, se não tiver, "Feriados no Brasil") viram itens `GOOGLE` e `FERIADO`. Só aparecem: se editam no
  Google. Evento de vários dias aparece em todos eles; com hora e menos de 24 h (uma noite que vira o dia), só no
  primeiro. Evento avisa no Telegram 1 h antes (ou no dia às 8h, se for o dia todo); feriado não avisa;
- **da casa para o Google:** compromissos, contas, faturas, consultas, vacinas, mêsversários e cuidados dos carros vão para a agenda "Casa",
  criada pela API na conta do usuário (escopo `calendar.app.created`; o resto é só leitura, `calendar.readonly`). Só o
  que mudou é reenviado (hash do evento); o que sumiu da casa é apagado lá. Editar ou apagar um desses eventos direto
  no Google não é percebido: ele só é reescrito (ou recriado) quando o item muda na casa.
  Os eventos vão sem lembrete do Google (o alerta é o do Telegram).

Desconectar apaga a agenda "Casa" do Google, revoga o acesso e esquece os eventos trazidos.
Pessoa com o acesso bloqueado não sincroniza: a ligação e o que já está nas duas agendas ficam como estavam, e a
sincronização volta sozinha quando ela é desbloqueada.

## Crescimento das crianças

Módulo `com.kowalski.casaapi.crescimento`: famílias, crianças, medidas com os percentis da OMS e fotos.
Foi feito para **poder virar um produto separado** (com app iOS/Android) sem reescrever:

- **Código isolado:** nada do módulo importa outros pacotes do casa-api (garantido pelo `ArquiteturaCrescimentoTest`).
  A ligação com o login é pelas interfaces `crescimento.identidade.UsuarioAtual` e `DiretorioUsuarios`, implementadas
  em `config/crescimento/IdentidadeCrescimento` (pessoa logada do casa). No produto, só essa classe muda.
- **Banco próprio:** schema `crescimento` (script `src/main/resources/db/crescimento/V1__estrutura.sql`, aplicado à mão
  como os demais). Nenhuma chave estrangeira para tabelas do casa: o usuário é guardado só pelo id.
- **Família como unidade:** cada família tem membros `RESPONSAVEL` (alteram tudo) ou `LEITOR` (avós, só veem). Quem
  não é membro recebe 404, para não revelar que a criança existe. O ADMIN do casa **não** vê famílias de que não faz parte.
- **Curvas da OMS:** tabelas LMS oficiais por dia de vida, de 0 a 5 anos (`resources/crescimento/oms`, do pacote
  [anthro](https://github.com/WorldHealthOrganization/anthro) da OMS), com escore-z, percentil e o ajuste da OMS além de
  ±3 DP no peso. Prematuros (< 37 semanas) usam a idade corrigida até os 2 anos.
- **Alertas** (`/resumo`): medida fora de P3–P97, duas linhas de percentil cruzadas, peso que caiu, ganho de peso
  abaixo do esperado e pesagem atrasada.
- **Fotos em disco** atrás de `FotoStorage` (`DiscoFotoStorage` hoje; S3/MinIO no produto):
  - pasta `CRESCIMENTO_FOTOS_DIRETORIO` (no servidor, `/opt/crescimento` no NVMe, montada em `/dados/crescimento`), com o
    arquivo `.armazenamento-crescimento`. Sem ele a API responde 503 em vez de gravar no lugar errado (disco caído);
  - cada foto vira 3 JPEGs (`original`, `media` 1600 px, `mini` 480 px) em `{familia}/{crianca}/{ano}/{uuid}-{variante}.jpg`,
    endireitados pela orientação EXIF e **sem metadados** (a localização GPS é descartada). A data em que foi tirada é
    guardada no banco. A mesma foto enviada de novo não é duplicada (SHA-256);
  - as imagens (`GET /v1/crescimento/fotos/{id}/arquivo?v=MINI|MEDIA|ORIGINAL`) **só abrem com login** e para quem é
    da família da criança (estranho recebe 404). Como `<img>` não manda o cabeçalho `Authorization`, o front chama
    `POST /v1/crescimento/fotos/sessao`, que grava o cookie `casa_fotos` (o mesmo JWT, `HttpOnly`, `SameSite=Strict`,
    `Secure` em https, vence junto com o login) com `Path` só nas rotas das fotos; a API só aceita esse cookie no
    `GET` do arquivo. Ao sair, `DELETE /v1/crescimento/fotos/sessao` apaga o cookie e manda `Clear-Site-Data: "cache"`,
    para as fotos não ficarem guardadas no aparelho. O endereço de cada foto nunca muda,
    então ela fica no cache privado do navegador por um ano (`private, immutable`) e abre na hora da segunda vez em diante;
  - limite de 25 MB por foto (Spring) e 30 MB no nginx do front; fotos acima de 16 MP são reduzidas na leitura
    (`CRESCIMENTO_FOTO_MAX_MEGAPIXELS`), uma por vez, para caber nos 512 MB de heap;
  - backup: a pasta das fotos entra no restic diário junto com o `/opt` (`/usr/local/sbin/backup-servidor.sh`), com a
    cópia no hd320; se o NVMe cair e voltar, os containers precisam reiniciar (o `remontar-discos.sh` avisa).

| Endpoint (`/v1/crescimento/...`) | |
|---|---|
| `GET/POST familias`, `PUT familias/{id}/membros`, `DELETE familias/{id}/membros/{usuarioId}` | Famílias e membros |
| `GET/POST familias/{id}/criancas`, `GET/PUT/DELETE criancas/{id}` | Crianças (o PUT também define a foto de perfil) |
| `GET/POST criancas/{id}/medicoes`, `PUT/DELETE criancas/{id}/medicoes/{medicaoId}` | Medidas com escore-z e percentil |
| `GET criancas/{id}/resumo` | Últimas medidas, ganho de peso, alertas, próxima consulta e a que passou sem registro |
| `GET criancas/{id}/curvas/{PESO\|COMPRIMENTO\|PERIMETRO}` | Linhas P3–P97 da OMS e os pontos da criança |
| `POST criancas/{id}/fotos` (multipart, campo `arquivo`), `GET criancas/{id}/fotos`, `GET/DELETE fotos/{id}` | Fotos |
| `GET fotos/{id}/arquivo?v=MINI\|MEDIA\|ORIGINAL&exp=&sig=` | A imagem (sem login; link assinado) |
| `GET criancas/{id}/linha-do-tempo?tipo=&soComFotos=&pagina=&tamanho=` | Registros e medições avulsas, do mais recente ao mais antigo, com fotos, mês de vida e ganho de peso |
| `POST criancas/{id}/registros`, `GET/PUT/DELETE criancas/{id}/registros/{registroId}` | Diário: `PESAGEM`, `MOMENTO` ou `CONSULTA` (profissional, retorno), com fotos e medidas |
| `GET criancas/{id}/album` | Mêsversários (situação, capa, peso, aviso de mêsversário), primeiras vezes e momentos especiais |
| `PUT/DELETE criancas/{id}/album/{chave}`, `POST criancas/{id}/album/especiais` | Guardar fotos num lugar do álbum (`nascimento`, `mes-3`, `ano-1`, `primeira-sorriso`...) |
| `GET criancas/{id}/marcos`, `PUT/DELETE criancas/{id}/marcos/{marcoId}`, `POST criancas/{id}/marcos/fases/{faixaId}` | Marcos do desenvolvimento por fase (Caderneta da Criança), com idade corrigida e brincadeiras |
| `GET criancas/{id}/vacinas`, `PUT/DELETE criancas/{id}/vacinas/{vacinaId}`, `POST criancas/{id}/vacinas/extras` | Carteira de vacinação (calendário do SUS) e vacinas extras |
| `GET criancas/{id}/agenda` | Vacinas atrasadas (mais de 30 dias da data), as de tomar agora e as dos próximos 60 dias, consultas marcadas de hoje em diante e próximo mêsversário |
| `GET/POST criancas/{id}/consultas`, `PUT/DELETE criancas/{id}/consultas/{consultaId}` | Consultas marcadas ainda sem registro: marcar, remarcar e desmarcar |
| `GET/POST criancas/{id}/perguntas`, `PUT/DELETE criancas/{id}/perguntas/{perguntaId}` | Perguntas da família para levar à consulta |
| `GET/POST criancas/{id}/exames` (multipart: `arquivo`, `titulo`, `data`, `observacao`), `PUT/DELETE criancas/{id}/exames/{exameId}` | Exames (PDF ou imagem) |
| `GET criancas/{id}/exames/{exameId}/arquivo` | O arquivo do exame (exige login e ser da família) |

**Diário e álbum:** um lugar do álbum é um registro do diário com `album_chave` (no máximo um por lugar e criança),
então tudo o que vai para o álbum aparece também na linha do tempo. As fotos são enviadas antes (`POST .../fotos`) e
ligadas ao registro por `fotoIds`, na ordem; foto tirada de um registro é apagada (a de perfil só fica solta). Medidas
informadas num registro viram uma medição com percentil. Os mêsversários seguem `LocalDate.plusMonths` (quem nasceu em
31/01 faz 1 mês em 28/02), também usado no mês de vida da linha do tempo. Script: `db/crescimento/V2__diario_e_album.sql`.

**Consultas** (`crescimento.consulta`): uma consulta marcada fica em aberto até ser ligada a um registro `CONSULTA` do diário
(`consultaMarcadaId` no registro). O retorno informado no diário marca a próxima sozinho: mudar a data no registro muda a
marcada, tirar a data a desmarca; remarcar a consulta não muda o que está escrito no diário. Apagar o registro reabre a
consulta que ele tinha fechado e apaga o retorno que ele tinha marcado. Script: `db/crescimento/V10__consultas.sql`.

**Marcos e vacinas:** os catálogos ficam no código (`CatalogoMarcos`, `CatalogoVacinas`, com versão); o banco guarda
só o que foi registrado, pelo id do catálogo, que nunca deve ser reaproveitado com outro sentido. Marcos usam a idade
corrigida dos prematuros; vacinas, a idade real. Depois da última fase dos marcos (3 anos) não há fase atual
(`faixaAtualId` nulo). `POST criancas/{id}/marcos/fases/{faixaId}` marca sem data os que faltam de uma fase que já
passou. Scripts: `db/crescimento/V3__marcos_e_vacinas.sql` e `db/crescimento/V11__marco_sem_data.sql`.

**Datas das vacinas** (`CalculoDasDoses`): o catálogo segue o calendário do SUS de 2026 até 6 anos, com a idade máxima e o
intervalo mínimo de cada dose. Dose tomada depois da idade certa empurra a seguinte pelo intervalo (`explicacao` diz o motivo).
Se a anterior venceu sem registro, a seguinte fica `aguardaAnterior`: sem data conhecida, fora da agenda e dos avisos, mas pode
ser registrada. Dose anterior com prazo encerrado não segura a seguinte. Vacina só é `ATRASADA` depois de 30 dias da data; até
lá é `TOMAR_AGORA`. Gripe registrada nas vacinas extras (nome com "gripe" ou "influenza") ocupa a próxima dose de gripe livre.

**Exames:** PDF, JPG ou PNG até 25 MB, com nome, data e observação. O tipo é conferido pelo conteúdo (não pelo nome);
imagens são regravadas em JPEG, endireitadas e **sem metadados** (GPS); PDFs ficam como vieram. Os arquivos ficam no
mesmo armazenamento das fotos, em `exames/{familia}/{crianca}/{uuid}.pdf|.jpg`, e **só saem com login** de quem é da
família (`GET .../exames/{id}/arquivo`, sem link público, `Cache-Control: no-store`); o front mostra por um endereço
`blob:` local. O mesmo arquivo enviado de novo não é duplicado (SHA-256). Excluir a criança apaga os exames.
Script: `db/crescimento/V6__exames.sql`.

**Sem IA:** nenhuma IA tem acesso a dados pessoais, em nenhuma parte do sistema. A integração com IA do módulo foi
**removida em 23/11/2026** (as tabelas dela são apagadas por `db/crescimento/V7__remove_ia.sql`, aplicado pelo
usuário). O `ArquiteturaCrescimentoTest` falha se o módulo voltar a ter pacote de IA, cliente HTTP ou menção a serviços
de IA, e o `SemIaTest` falha se qualquer código da API mencionar um serviço de IA.

**Para levar a outro projeto:** copie o pacote `crescimento`, `resources/crescimento`, `db/crescimento` e os testes;
implemente `UsuarioAtual`/`DiretorioUsuarios` com o login do produto; exporte o schema (`pg_dump -n crescimento`) e a
pasta das fotos.

**Mudar a pasta das fotos** (feito em 12/2026, do HD de mídia para `/opt/crescimento` no NVMe). Quem roda é o usuário
(a pasta tem dados pessoais): parar a API (`docker compose stop casa-api`), copiar com `rsync -aHAX` mantendo o dono
`10001:10001` e o arquivo `.armazenamento-crescimento`, conferir com `rsync -aHAXn --checksum --delete` (não pode
listar nada), trocar o `source` do volume no `docker-compose.yml`, subir com `docker compose up -d casa-api` e conferir
o health e uma foto na tela. Conferir que a pasta nova entra no backup (dentro do `/opt` ela já entra) e tirar a antiga
do `backup-servidor.sh`; manter a antiga por alguns dias antes de apagar.

## Autenticação e permissões

- **Login:** `POST /v1/auth/login` com `{ "email", "senha" }` devolve um JWT. Envie em todas as outras
  chamadas como `Authorization: Bearer <token>`. Cinco senhas erradas seguidas bloqueiam o e-mail por
  15 minutos, e 20 senhas erradas vindas do mesmo endereço bloqueiam esse endereço por 15 minutos (resposta 429,
  com aviso no log). O endereço é o do cliente: a API só aceita o `X-Forwarded-For` vindo da rede interna do Docker
  (o nginx do front); quem chama a porta 8080 direto não consegue trocá-lo. E-mail e senha têm no máximo 254 e 128
  caracteres. A senha nova que o admin define libera na hora o e-mail bloqueado.
- **Senha nova:** cada pessoa troca a sua em `POST /v1/auth/senha`, e o admin define a dos outros no cadastro. As duas
  formas encerram as sessões abertas daquela pessoa; quem troca a própria recebe um token novo e continua dentro.
- **Papéis:**
  - `ADMIN` vê e altera dados de qualquer pessoa, é o único que cria, altera e exclui pessoas e o único
    que acessa o monitoramento do servidor (`/v1/servidor/**`).
  - `USUARIO` só acessa os próprios dados; pedir os de outra pessoa (por `pessoa` ou `pessoaId`) responde 403.
- **Integrações:** o cabeçalho `X-API-KEY` (variável `API_KEY`) dá o papel `INTEGRACAO`, aceito apenas
  em `POST /v1/servidor/ventilacao` e `POST /v1/ar-condicionado` (usados pelo Home Assistant para gravar a ventilação do servidor e os ares).
- **Rotas públicas:** login, `/actuator/health` e a documentação Swagger (desligada por padrão; ver abaixo).

## Swagger / OpenAPI

Fica desligado por padrão, para não mostrar o mapa da API a quem chega sem login. Para usar, suba com
`SWAGGER_ENABLED=true` (desenvolvimento).

- UI: `http://<host>:8080/casa-api/swagger-ui.html` (ou `http://<host>:3000/casa-api/swagger-ui.html` pelo front)
- JSON: `/casa-api/v3/api-docs`

Para testar endpoints protegidos: execute `POST /v1/auth/login`, copie o `token`, clique em
**Authorize** e cole no esquema `jwt`. A autorização fica salva no navegador entre recarregamentos.

Toda operação, parâmetro e campo de request/response tem descrição e exemplo, escritos com as
anotações `@Tag`, `@Operation`, `@Parameter`, `@ApiResponse` e `@Schema` nos controllers e records
(`api/v1`). As respostas de erro padrão (400, 401, 403, 500) são acrescentadas a todas as operações por
`config/OpenApiConfig`, sempre com o corpo `ErroResponse`. **Ao criar um endpoint, documente-o do
mesmo jeito.**

## Endpoints

Resumo; detalhes, parâmetros e exemplos no Swagger. Mês/competência é sempre `aaaa-mm`.

| Grupo | Método e caminho | Descrição |
|---|---|---|
| Autenticação | `POST /v1/auth/login` | Login (público); devolve token e usuário |
| | `GET /v1/auth/me` | Usuário logado |
| | `POST /v1/auth/senha` | Troca a própria senha (`{"senhaAtual", "novaSenha"}`, a nova de 8 a 72 caracteres), encerra as outras sessões da pessoa e devolve um token novo. Senha atual errada: 400, e conta no mesmo limite de tentativas do login |
| Agenda | `GET /v1/agenda?de&ate` | Agenda do usuário logado no período (até 400 dias): compromissos marcados, vencimentos das contas, fatura do cartão e consultas, vacinas e mêsversários das crianças das famílias dele; para `ADMIN`, também os cuidados dos carros |
| | `POST /v1/agenda/compromissos` · `GET/PUT/DELETE /v1/agenda/compromissos/{id}` | Compromissos (título, data, hora, local, observação e alerta: `NENHUM`, `NA_HORA`, `UMA_HORA_ANTES`, `NO_DIA` às 8h ou 1 h antes se o compromisso for antes das 9h, `NA_VESPERA` às 19h) |
| | `DELETE /v1/agenda/compromissos/{id}/datas/{data}` | Pula uma data do compromisso que se repete (400 se a data não é da repetição); pular a última que resta exclui o compromisso |
| | `POST/DELETE /v1/agenda/compromissos/{id}/concluido` | Marca ou desfaz o compromisso como feito |
| | `GET/PUT /v1/agenda/configuracao` · `POST /v1/agenda/configuracao/teste-telegram` | Chat do Telegram do usuário; mensagem de teste |
| | `GET/DELETE /v1/agenda/google` · `POST /v1/agenda/google/conexao` · `POST /v1/agenda/google/conexao/concluir` · `POST /v1/agenda/google/sincronizacao` | Google Agenda do usuário: estado, desconectar, começar e terminar a conexão, sincronizar agora |
| Compras | `GET /v1/compras?pessoa&cartao` | Compras sem parcelas, filtradas no banco |
| | `GET /v1/compras/parcelas?de&ate&pessoa&cartao` | Parcelas de um período (até 36 meses) numa chamada |
| | `GET /v1/compras/parcelas/{ano}/{mes}?pessoa&cartao&ultimaParcela` | Parcelas de um mês |
| | `POST /v1/compras` | Cadastra compra e gera as parcelas a partir de `primeiraFatura` (aaaa-mm; vazia, calculada pelo fechamento do cartão) e divide entre pessoas separadas por vírgula. A categoria é obrigatória |
| Cartões | `GET/POST /v1/cartoes` · `PUT/DELETE /v1/cartoes/{id}` | Cadastro dos cartões, só administrador: nome, dia de fechamento (1 a 31, opcional; com o vencimento, define a fatura das compras novas) e dia de vencimento da fatura (1 a 31, opcional; usado pela agenda). Só exclui cartão sem compras |
| | `GET /v1/cartoes/faturas-em-aberto` | Fatura não paga mais antiga de cada cartão (a partir de 12 meses atrás), com mês, total de todas as pessoas e vencimento, só administrador |
| | `PUT /v1/compras/{id}` · `DELETE /v1/compras/{id}` | Edita (recria parcelas; sem `primeiraFatura`, só muda de fatura se a data ou o cartão mudar) · exclui |
| Contas | `GET /v1/contas?pessoaId` | Contas da pessoa, com parcela atual e saldo |
| | `POST /v1/contas` · `PUT /v1/contas/{id}?aPartirDe` | Cadastra · edita a partir de um mês |
| | `DELETE /v1/contas/{id}?aPartirDe` | Exclui ou encerra a partir de um mês |
| | `GET /v1/contas/lancamentos?pessoaId&de&ate` | Lançamentos mês a mês (gerados sob demanda) |
| | `PATCH /v1/contas/lancamentos/{id}` | Marca pago e/ou informa valor real |
| Despesas | `GET /v1/despesas/{ano}?pessoa` | Totais do cartão por mês |
| Faturas | `GET /v1/faturas?pessoaId&de&ate` · `PUT /v1/faturas/{ano}/{mes}/cartoes/{cartaoId}` | Faturas da pessoa por cartão e mês (até 36 meses), com vencimento, total das parcelas dela e se está paga. O `PUT` marca o cartão inteiro, a mesma marcação da Gestão de Cartão; usuário comum só marca cartão em que tem parcela no mês |
| Renda | `GET` · `PUT /v1/rendas/{ano}/{mes}?pessoaId` | Renda do mês (herda do último mês informado; sem valor próprio vale a renda do cadastro da pessoa, `doCadastro`; vazio ou zero volta a usar a do cadastro a partir do mês) |
| Categorias | `GET /v1/categorias` · `PUT /v1/categorias/{id}/grupo` | Categorias com o grupo na regra 50/30/20 (`ESSENCIAL`, `ESTILO_DE_VIDA` ou vazio). Classificar é só para administrador |
| Filtros | `GET /v1/filtros/{anos,meses,pessoas,cartoes,categorias,tipos-lancamento}` | Opções das telas |
| Orçamento do cartão | `GET` · `PUT /v1/orcamentos-cartao/{ano}/{mes}?pessoaId` | Teto de gastos no cartão no mês (herda do último mês informado; sem valor próprio vale o orçamento do cadastro da pessoa, `doCadastro`; vazio ou zero volta a usar o do cadastro a partir do mês) |
| Erros da tela | `POST /v1/erros-tela` | O front envia o erro que derrubou uma tela (mensagem, pilhas, endereço sem parâmetros, versão, navegador); a API grava no log, com a pessoa logada, e em `/var/log/casa-api/erros-tela.log` no servidor (5 arquivos de 5 MB). Nada vai para o banco |
| Pessoas | `GET /v1/pessoas` | Lista (sem senha; a `renda` e o `orcamentoCartao` do cadastro só vêm para `ADMIN` e para a própria pessoa) |
| | `POST /v1/pessoas` · `PUT` · `DELETE /v1/pessoas/{id}` | Só `ADMIN` |
| Geração solar | `GET /v1/geracao-solar?data` | Potência ao longo do dia e total do dia (do histórico do Home Assistant). Toda a geração solar é só `ADMIN` |
| | `GET /v1/geracao-solar/{ano}/{mes}` · `GET /v1/geracao-solar/{ano}` | Geração por dia · por mês (por mês, vale o maior total entre o Home Assistant e o relatório anual importado) |
| | `GET /v1/geracao-solar/saude` | Saúde do sistema: situação (`OK`, `ATENCAO`, `PROBLEMA`), alertas e a última leitura. Urgentes: sem leitura de potência há mais de 60 min entre 9h e 16h, ontem abaixo de 0,5 kWh. Atenção: 3 dias completos abaixo de 40% da mediana dos 30 anteriores (com pelo menos 10 dias), os dois medidores com mais de 15% de diferença em 2 dias. Vão pelo Telegram aos admins, uma vez por ocorrência (`AvisoDoSolarNoTelegram`, a cada 15 min, `geracao.aviso-cron`) |
| | `GET`/`PUT /v1/geracao-solar/sistema` | Custo e data da instalação do sistema, um cadastro só para a casa (`public.sistema_solar`). Vazio apaga; custo maior que zero, com 2 casas; data a partir de 2000 e que não seja no futuro |
| | `GET /v1/geracao-solar/retorno?ano=&mes=` | Economia do mês, do ano e desde a instalação (kWh × tarifa do usuário; sem tarifa, vazia), a geração do mesmo mês no ano anterior e o retorno: fração do custo já devolvida e meses que faltam pela média dos últimos 12 meses completos (0 = já se pagou; o mês da instalação só entra na média se ela foi no dia 1). Sem data da instalação, conta desde o primeiro mês com geração, sempre sobre os mesmos anos, qualquer que seja o mês escolhido |
| | `POST /v1/geracao-solar/relatorio-anual` | Importa a produção de cada mês do relatório anual do inversor, em JSON (`{"ano": "2024", "1": "382.60", …, "12": "461.20"}`); meses ausentes ou zerados ficam de fora e reimportar substitui (só `ADMIN`) |
| Carros | `GET /v1/veiculos` | Carros monitorados com dados da FIPE, ficha técnica, cuidados, última quilometragem e histórico mês a mês (a API grava o valor do mês todo dia às 7h10; `FIPE_COLETA_CRON`) (só `ADMIN`) |
| | `POST /v1/veiculos` · `PUT /v1/veiculos/{id}` · `DELETE /v1/veiculos/{id}` | Cadastra (confere na FIPE) · altera · exclui um carro com os cuidados e as quilometragens dele (só `ADMIN`; o histórico da FIPE fica) |
| | `POST /v1/veiculos/{id}/cuidados` · `PUT/DELETE /v1/veiculos/{id}/cuidados/{cuidadoId}` · `POST /v1/veiculos/{id}/cuidados/{cuidadoId}/feito` | Cuidados do carro: acrescenta · altera · exclui · marca como feito hoje e diz quando vence de novo (só `ADMIN`) |
| | `POST /v1/veiculos/{id}/quilometragens` · `DELETE /v1/veiculos/{id}/quilometragens/{registroId}` | Registra a quilometragem de hoje (não pode ser menor que a última) · apaga o último registro (só `ADMIN`) |
| | `GET /v1/veiculos/fipe/marcas[/{marca}/modelos[/{modelo}/anos[/{ano}]]]` · `GET /v1/veiculos/fipe/codigos/{codigo}/anos[/{ano}]` | Pesquisa na tabela FIPE (parallelum; `FIPE_URL`, `FIPE_TOKEN` opcional) (só `ADMIN`) |
| Servidor (só `ADMIN`) | `GET /v1/servidor/agora` | Leitura ao vivo: CPU por núcleo, carga, memória, temperaturas, discos e rede |
| | `GET /v1/servidor/discos/previsao` | Discos que estão enchendo: crescimento por dia (mediana dos últimos 30 dias) e dias até encher |
| | `GET /v1/servidor/dia?data` | Mín/média/máx do dia, série a cada 5 min, espaço e temperatura dos discos (padrão: hoje); `hdTemperaturaMax` é o pico só dos HDs |
| | `GET /v1/servidor/dias?de&ate` | Estatísticas por dia (padrão: últimos 30 dias; até 366 por consulta) |
| | `GET /v1/servidor/ventilacao` | Ventoinhas agora: tomada, temperaturas e limites que o HA usa, desde quando e tempo ligadas hoje |
| | `GET /v1/servidor/ventilacao/dia?data` · `GET /v1/servidor/ventilacao/dias?de&ate` | Um ponto por minuto e períodos ligadas · tempo ligadas por dia |
| | `POST /v1/servidor/ventilacao` | Grava a leitura do minuto (Home Assistant, `X-API-KEY`; tabela `amostra_ventilacao`) |
| Ar-condicionado (só `ADMIN`) | `GET /v1/ar-condicionado` | Cada ar agora: modo, ajustado, ambiente, filtro, esforço do compressor (potência sobre a referência do ar: o percentil 95 dos minutos ligado nos últimos 30 dias, a partir de 10 h medidas, ou a potência da etiqueta; ≥ 80% máximo, ≥ 40% médio. Sem referência, pela distância entre ambiente e ajustado), minutos seguidos no máximo e há quanto tempo está no estado atual (queda de conexão no meio não conta como mudança) e alertas (no máximo há 1 h, ajuste abaixo de 24 °C, sem conexão há 15 min, sem leitura, não desligou na hora programada, ligado além do limite escolhido), a hora de desligar sozinho (`desligaEm`), a que falhou (`naoDesligouEm`) e o limite (`limiteLigadoHoras`). "No máximo há 1 h", "não desligou" e "ligado além do limite" também vão pelo Telegram aos admins, uma vez por ocorrência (`AvisoDoArNoTelegram`, a cada 5 min) |
| | `GET /v1/ar-condicionado/dia?data` · `GET /v1/ar-condicionado/dias?de&ate` · `GET /v1/ar-condicionado/horas?de&ate` · `GET /v1/ar-condicionado/sol?de&ate` | Por aparelho: um ponto por minuto e períodos no máximo · minutos ligado, no máximo e sem potência medida por dia · % ligado em cada hora · consumo e a parte dele que cabe na geração solar da mesma hora, só nas horas com geração registrada (padrão: 30 dias) |
| | `PUT /v1/ar-condicionado/potencia-nominal` | Potência da etiqueta de um ar (`{aparelho, watts}`, 100 a 20.000 W; `null` apaga), gravada em `ar_condicionado_aparelho` no MariaDB do monitoramento |
| | `POST /v1/ar-condicionado/comando` | Manda um comando a um ar pelo Home Assistant (`climate.turn_on`/`turn_off`/`set_temperature`/`set_hvac_mode`): `{aparelho, acao: LIGAR\|DESLIGAR\|TEMPERATURA\|MODO, temperatura (16 a 30 °C), modo (cool, heat, dry, fan_only, heat_cool, auto)}`. Só `ADMIN` (a `X-API-KEY` não serve). Espera o HA até 30 s; comando recusado pelo ar dá 400, HA fora do ar, sem `HA_URL`/`HA_TOKEN` ou token recusado dá 503 |
| | `PUT /v1/ar-condicionado/desligar-em` | Desliga o ar sozinho daqui a 1, 2, 4 ou 8 h (`{aparelho, horas}`; `null` cancela), só com o ar ligado. A API confere a cada minuto (`ProgramacaoDoAr`) e manda o comando pelo Home Assistant; se o ar não obedecer em 10 min, ou se a API ficar mais de 1 h fora na hora marcada, vira o alerta `NAO_DESLIGOU`. Ar desligado antes por qualquer meio apaga a programação |
| | `PUT /v1/ar-condicionado/limite-ligado` | Avisa quando o ar passar de 4, 6, 8, 10, 12, 16 ou 20 h ligado (`{aparelho, horas}`; `null` não avisa). Não avisa com desligamento programado. Os dois ficam em `ar_condicionado_programacao`, criada pela API no MariaDB do monitoramento |
| | `POST /v1/ar-condicionado` | Grava as leituras do minuto, uma por aparelho (Home Assistant, `X-API-KEY`; tabela `amostra_ar_condicionado` no MariaDB do monitoramento) |
| | `GET /v1/servidor/internet` | Internet agora (internet.json) e o último teste de velocidade |
| | `GET /v1/servidor/internet/dia?data` · `GET /v1/servidor/internet/dias?de&ate` | Série do dia e resumo · resumo por dia (até 366 dias) |
| | `GET /v1/servidor/internet/velocidade?de&ate` | Testes de velocidade do período |
| Pi-hole (só `ADMIN`) | `GET /v1/servidor/pihole/resumo` | Bloqueio ligado ou pausado, consultas e bloqueios das 24 h, aparelhos, domínios nas listas, servidores DNS, tipos e situações das consultas e o gráfico em blocos de 10 min |
| | `GET /v1/servidor/pihole/ranking?quantidade` · `GET /v1/servidor/pihole/aparelhos` · `GET /v1/servidor/pihole/sistema` | Mais consultados, bloqueados e aparelhos que mais consultam · aparelhos da rede · versões (e atualização), uso, mensagens e banco |
| | `GET /v1/servidor/pihole/consultas?dominio&cliente&tipo&situacao&inicio&cursor&quantidade` | Registro de consultas, da mais nova para a mais antiga (até 500 por página; `*` como coringa) |
| | `PUT /v1/servidor/pihole/bloqueio` · `POST /v1/servidor/pihole/listas/atualizar` · `POST /v1/servidor/pihole/dns/reiniciar` | Liga, desliga ou pausa por um tempo (`{"ligado": false, "segundos": 300}`) · atualiza as listas (gravity; 409 se já está rodando) · reinicia o DNS |
| | `GET`·`POST /v1/servidor/pihole/dominios` · `PUT`·`DELETE /v1/servidor/pihole/dominios/{id}` | Domínios permitidos e bloqueados (exatos ou regex): lista, adiciona, ativa/desativa e comenta, remove |
| | `GET`·`POST /v1/servidor/pihole/listas` · `PUT`·`DELETE /v1/servidor/pihole/listas/{id}` | Listas de bloqueio e de permissão (adlists); a lista nova vale depois de atualizar as listas |
| | `DELETE /v1/servidor/pihole/mensagens/{id}` | Apaga um aviso do Pi-hole. Pi-hole fora do ar, sem configuração ou com a senha recusada responde 503 |
| Passagens (só `ADMIN`) | `GET /v1/passagens?dias` | Rotas, séries de preço e alertas (padrão: 30 dias; 0 = tudo). Cada rota traz a primeira ida de amanhã em diante, por quantos minutos um preço vale como preço de agora e a faixa do melhor preço de cada dia nos últimos 30 dias (qualquer que seja o `dias` pedido) |
| | `POST /v1/passagens/rotas` · `PUT /v1/passagens/rotas/{id}` | Cadastra · edita uma rota (o robô confere a cada 30 s) |
| | `PUT /v1/passagens/rotas/{id}/ativa` | Pausa (`{"ativa": false}`) ou retoma (`{"ativa": true}`); não retoma rota com todas as datas passadas |
| | `DELETE /v1/passagens/rotas/{id}?historico` | Remove a rota; `historico=true` apaga também preços e alertas |
| | `GET /v1/passagens/compras` | Passagens compradas, da compra mais nova para a mais antiga, com a média de 30 dias do trecho no dia da compra |
| | `POST /v1/passagens/compras` · `PUT /v1/passagens/compras/{id}` | Registra a compra, pausa a rota e, com `naAgenda`, cria o compromisso da ida até a volta na Agenda de quem comprou · edita e leva o compromisso junto. Se só a Agenda falhar, a compra fica gravada e a resposta traz `falhouNaAgenda`; salvar a edição de novo tenta a Agenda outra vez |
| | `DELETE /v1/passagens/compras/{id}?tirarDaAgenda` | Desfaz a compra, sem retomar a rota; `tirarDaAgenda=true` apaga também o compromisso de quem está desfazendo |
| Preços (só `ADMIN`) | `GET /v1/precos?dias` | Produtos do robô de preços com último/menor preço, média de 30 dias (só a partir de 8 buscas), pontos do gráfico e alertas (padrão: 30 dias; 0 = tudo). Cada produto diz se o último preço ainda vale como preço de agora (até 24 h ou 4 intervalos do robô, o que for maior) e quantas vezes seguidas o robô não achou nada; a oferta do Inter Shop traz o cashback separado (preço cheio, percentual e valor de volta). Traz também a faixa do menor preço de cada dia (menor, maior, média e dias com preço) nos últimos 30 e nos últimos 90 dias, qualquer que seja o `dias` pedido. Produto comprado que continua vigiado traz `vigia`, com o valor pago e o último dia |
| | `POST /v1/precos/produtos` · `PUT /v1/precos/produtos/{id}` | Cadastra · edita ou pausa (`ativo: false`) um produto (o robô confere a cada minuto). Mudar o termo, as palavras ou o preço mínimo faz o robô buscar de novo |
| | `PUT /v1/precos/produtos/{id}/ativo` | Pausa (`{"ativo": false}`) ou retoma (`{"ativo": true}`) |
| | `GET /v1/precos/produtos/{id}/palavras-do-anuncio?titulo` | Palavras de um anúncio errado que podem ser proibidas, com os anúncios e a quantidade de preços que cada uma tiraria |
| | `POST /v1/precos/produtos/{id}/palavras-proibidas` | Proíbe a palavra (`{"palavra": "vitrine"}`), apaga os preços e alertas dos anúncios que a têm (sem desfazer) e faz o robô buscar de novo |
| | `DELETE /v1/precos/produtos/{id}` | Exclui o produto com o histórico de preços e alertas |
| | `GET /v1/precos/compras` | Produtos comprados, da compra mais nova para a mais antiga, com a média dos 30 dias até o dia da compra (só a partir de 8 buscas) |
| | `POST /v1/precos/compras` · `PUT /v1/precos/compras/{id}` | Registra a compra (dia de hoje ou de até 1 ano atrás) e pausa o produto; com `vigiar`, ele fica ativo até 7 dias depois da compra e a API pausa no fim do prazo (confere de hora em hora) · edita; o dia só é conferido se mudar, e aí refaz a média e o prazo da vigia. Pausar ou excluir o produto também encerra a vigia |
| | `DELETE /v1/precos/compras/{id}` | Desfaz a compra e encerra a vigia, sem retomar nem pausar o produto |

## Erros

Todo erro responde JSON no formato `{ "mensagem": "texto para o usuário" }`
(`comum/ApiExceptionHandler` e `config/security/ErroSegurancaJson`):

| Status | Quando |
|---|---|
| 400 | Validação (Bean Validation ou `RegraDeNegocioException`), JSON inválido, parâmetro faltando ou de tipo errado |
| 401 | Sem token, token inválido/expirado, credenciais erradas |
| 403 | Sem permissão (dados de outra pessoa, ação só de admin) |
| 404 | Recurso não encontrado (`RecursoNaoEncontradoException`) ou rota inexistente |
| 405 / 415 | Método não suportado / corpo que não é JSON |
| 429 | Login bloqueado por excesso de tentativas |
| 503 | Serviço externo fora do ar: monitoramento (MariaDB ou sistema), Home Assistant, FIPE ou Pi-hole (`ServicoIndisponivelException`) |
| 500 | Erro inesperado (detalhe só no log, nunca na resposta) |

## Estrutura do código

```
src/main/java/com/kowalski/casaapi/
├── api/v1/
│   ├── controller/   # Endpoints REST (documentados com OpenAPI)
│   ├── input/        # Corpos de requisição (records)
│   ├── response/     # Corpos de resposta (records)
│   ├── dto/          # DTOs de integração (leitura do inversor)
│   └── handler/      # ApiExceptionHandler: exceção → status + {"mensagem"}
├── business/
│   ├── auth/         # Login, JWT e usuário logado
│   ├── service/      # Regras de negócio (interfaces + impl/)
│   ├── repository/   # Spring Data JPA
│   ├── dao/          # Consultas nativas (filtros e totais de despesas)
│   ├── model/        # Entidades JPA
│   ├── enumerator/   # Papel, TipoConta, Meses
│   ├── monitor/      # Saúde do servidor: /proc, /sys e host, coleta agendada e histórico no MariaDB
│   └── exception/    # RecursoNaoEncontradoException, ServicoIndisponivelException
├── config/           # Segurança, CORS, OpenAPI, filtro da API key, DataSource do monitoramento
└── util/             # Competencias (datas aaaa-mm), Util
src/main/resources/
├── application.yaml
└── db/migration/     # Scripts SQL (aplicados pelo Flyway: docker compose run --rm migrar)
```

## Testes

```bash
mvn test
```

São testes unitários (services com mocks) e de fatia web (`@WebMvcTest`): contrato dos endpoints,
regras de segurança e formato dos erros. O leitor do monitoramento é testado com um `/proc` e um `/sys`
falsos em pasta temporária, e o nome dos containers com respostas no formato da API do Docker. Esses testes não acessam
o banco.

**Migrations** (`MigrationsTest`, só lê arquivos): todo script de `src/main/resources/db` precisa poder ser reaplicado
(`IF [NOT] EXISTS` ou um bloco `DO $$`), estar na tabela de migrations deste README, e o `estrutura.sql` dos testes e2e
precisa ter o resultado de todos eles (tabelas e colunas criadas, e as apagadas fora). Ao criar uma migration, acrescente
o DDL ao `estrutura.sql` (ou gere de novo com `pg_dump --schema-only` depois de aplicar).

**Testes de ponta a ponta** (`CasaApiE2ETest`): `bash e2e/rodar.sh` sobe numa rede Docker isolada um PostgreSQL 18
com a estrutura do banco (`src/test/resources/e2e/estrutura.sql`, gerada com `pg_dump --schema-only`, mais os dados
mínimos de `dados.sql`) e um MariaDB vazio, sobe a API inteira e a testa por HTTP, apagando tudo no fim. Precisa de
Docker; não toca nos bancos de produção. Ao criar tabelas novas, gere o `estrutura.sql` de novo. O hook pre-commit
roda esse script antes de cada commit, e o casa usa a mesma estrutura nos testes E2E dele (`CASA_API_DIR`).
O admin de teste (`admin@e2e.local`) nasce no `dados.sql` com papel ADMIN e **sem senha**: a cada rodada o `rodar.sh`
sorteia a senha e grava o hash BCrypt (com `pgcrypto`, criada e apagada na hora) só no banco temporário, e os testes a
recebem por `E2E_EMAIL`/`E2E_SENHA`. Nenhuma senha nem hash fica no git.

## Notas de desempenho

- As associações `Compra ↔ CompraParcela` são `LAZY`. As consultas de parcelas trazem compra e
  categoria com `JOIN FETCH`, e `default_batch_fetch_size: 100` cobre os demais casos — evite voltar
  para `EAGER`, que gerava uma consulta por compra.
- Filtros por mês usam intervalo de datas (`dataParcela >= início AND < fim`), que aproveita o índice
  `ix_compra_parcela_data` (coluna `data`); não use `date_part`/conversão para texto no `WHERE`.
- Para várias competências, prefira `GET /v1/compras/parcelas?de&ate` a uma chamada por mês.
- Consultas acima de 1 s são registradas no log (`LOG_QUERIES_SLOWER_THAN_MS`).

## Histórico de versões

Cada commit gera uma versão (major.minor.patch). A mais recente fica no topo.

### 12.22.1 — 26/12/2026

A agenda do Google de quem está com o acesso bloqueado deixa de ser sincronizada e volta a sincronizar quando a pessoa é desbloqueada.

- Corrigida a sincronização com o Google Agenda: pessoas bloqueadas são puladas, sem acessar a conta Google delas nem apagar os eventos já importados, e as demais seguem sincronizando normalmente
- Retomada da sincronização após o desbloqueio, sem precisar conectar a conta Google de novo
- Unificada em PessoaService a verificação de pessoa ativa, usada agora pela agenda e pelo Crescimento, sem mudança de comportamento no Crescimento
- Testes novos para pessoa ativa, bloqueada e inexistente, para a sincronização com pessoa bloqueada e desbloqueada e para a identidade do Crescimento

### 12.22.0 — 26/12/2026

O monitoramento do servidor passa a prever quando cada disco enche, avisar quais discos estão fora do ar e separar a temperatura máxima dos HDs.

- Endpoint GET /v1/servidor/discos/previsao (só para administradores): mostra quanto cada disco cresce por dia e em quantos dias enche nesse ritmo
- Previsão calculada pela mediana de crescimento dos últimos 30 dias: só aparecem discos que estão crescendo, com 7 dias medidos ou mais e medição de hoje ou de ontem; após a troca de um disco, só contam as medições do tamanho novo
- Novo campo discosForaDoAr em GET /v1/servidor/agora: lista os discos de MONITOR_DISCOS que não estão montados no host ou não deixam medir o espaço
- Novo campo discosConferidos em GET /v1/servidor/agora: fica falso quando as montagens do host não puderam ser lidas, caso em que nenhum disco é dado como fora do ar
- Novo campo hdTemperaturaMax no resumo de GET /v1/servidor/dia e GET /v1/servidor/dias: maior temperatura só entre os HDs, sem NVMe e SSD; disco de tipo desconhecido conta como HD
- Testes unitários, de contrato, de segurança e e2e para a previsão, os discos fora do ar e o pico de temperatura dos HDs

### 12.21.0 — 26/12/2026

Cada pessoa pode trocar a própria senha, e toda senha nova encerra as sessões abertas nos outros aparelhos.

- Endpoint `POST /v1/auth/senha` para trocar a própria senha: confere a senha atual, exige uma nova diferente e devolve um token novo para o aparelho que fez a troca; senha atual errada conta no mesmo limite de tentativas do login.
- Encerramento de todas as sessões da pessoa quando a senha muda, pela própria pessoa ou pelo admin; os tokens emitidos antes desta versão continuam valendo até expirar ou até a primeira troca de senha.
- Bloqueio por senhas erradas agora informa quantos minutos faltam, e uma senha nova definida pelo admin libera na hora o e-mail bloqueado (o bloqueio por endereço continua).
- Limite máximo de 72 caracteres para senhas novas (acento conta por dois), além do mínimo de 8.
- Alterada a edição de pessoas (`PUT /v1/pessoas/{id}`): o admin não muda mais a própria senha por ela, só por `POST /v1/auth/senha`.
- Corrigido o risco de uma alteração simultânea no cadastro, como a do Telegram ou da tarifa de energia, desfazer a troca de senha.
- Migração de banco `V41__versao_da_sessao.sql`, a aplicar no servidor: cria a coluna `versao_sessao` na tabela `pessoa`, com valor padrão 0.

### 12.20.1 — 26/12/2026

Compras de produto registradas há mais de 1 ano voltam a poder ser corrigidas, desde que o dia da compra não mude.

- Corrigida a edição de compras com mais de 1 ano em Preços: valor pago e loja podem ser alterados sem o erro "Confira o ano da compra" quando o dia continua o mesmo
- Mantida a conferência da data (até hoje e no máximo 1 ano atrás) ao registrar uma compra e ao mudar o dia de uma compra existente
- Descrição do campo compradoEm na documentação da API atualizada com a regra da edição
- Novos testes para a correção de compra antiga no mesmo dia e para a recusa da troca por outro dia com mais de 1 ano

### 12.20.0 — 26/12/2026

Esta versão traz o "Comprei" para o monitor de preços: registra a compra de um produto, compara com a média da época e, se você quiser, continua vigiando o preço por 7 dias.

- Endpoint POST /v1/precos/compras registra a compra (valor pago, loja opcional e data de até 1 ano atrás) e pausa o produto. Com vigiar=true, ele continua ativo por 7 dias, contados da compra
- Endpoint GET /v1/precos/compras lista os produtos comprados, da compra mais nova para a mais antiga, com a média de 30 dias no dia da compra (vazia quando houve poucas buscas)
- Endpoint PUT /v1/precos/compras/{id} edita a compra. Mudar o dia refaz a média da época e o prazo da vigia, e o produto é pausado na hora se o prazo novo já passou
- Endpoint DELETE /v1/precos/compras/{id} desfaz a compra e encerra a vigia, sem mudar a situação do produto (pausado continua pausado)
- Novo campo vigia em cada produto do painel de preços, com o valor pago e o último dia da vigia
- Nova tarefa de hora em hora pausa os produtos com a vigia vencida. Pausar ou excluir o produto também encerra a vigia, e as compras continuam guardadas depois da exclusão
- Migração db/precos/V2__compras.sql, que cria a tabela precos.compra: precisa ser aplicada no servidor com docker compose run --rm migrar antes do deploy da API

### 12.19.0 — 25/12/2026

O monitor de preços passa a mostrar, para cada produto, o menor, o maior e o preço médio dos últimos 30 e 90 dias.

- Novos campos `trintaDias` e `noventaDias` no resumo de cada produto em GET /v1/precos, com `menor`, `maior`, `media` e `dias` (quantos dias tiveram preço); vêm vazios quando não há preço no período
- Faixas calculadas com o menor preço de cada dia, no horário de Brasília e com hoje incluído, sem depender do período pedido no painel
- Testes unitários e e2e dos limites de 30 e 90 dias, da virada do dia em Brasília e de produtos sem preço no período

### 12.18.0 — 25/12/2026

O monitor de preços passa a permitir tirar do histórico os anúncios que não são do produto, avisa quando o último preço já não vale como preço de agora e mostra o cashback separado do título.

- Endpoint POST /v1/precos/produtos/{id}/palavras-proibidas ("Não é este produto"): põe a palavra nas proibidas, apaga sem volta os preços e alertas dos anúncios guardados que a têm e faz o robô buscar de novo. Recusa palavra que faz parte da busca ou que não está em nenhum anúncio guardado
- Endpoint GET /v1/precos/produtos/{id}/palavras-do-anuncio: para cada palavra do título que pode ser proibida, mostra os anúncios que a têm e quantos preços sairiam do histórico, sem apagar nada
- Endpoint PUT /v1/precos/produtos/{id}/ativo: pausa ou retoma um produto sem reenviar o cadastro
- Novo campo `recente` no resumo de cada produto em GET /v1/precos: diz se o último preço ainda vale como preço de agora (até 24 h ou 4 intervalos do robô, o que for maior)
- Novo campo `falhasSeguidas` em cada produto: quantas vezes seguidas o robô procurou e não achou preço
- Média de 30 dias só aparece com 8 buscas ou mais no período; antes disso `media30Dias` vem vazia. Novos campos `minimoDaMedia` no painel e `buscasDaMedia` no resumo
- Novo campo `cashback` nas ofertas, com preço cheio, percentual e valor de volta do Inter Shop, que deixam de aparecer no meio do título
- Edição do termo, das palavras ou do preço mínimo de um produto faz o robô buscar de novo, e um preço bom já avisado pode ser avisado outra vez

### 12.17.0 — 25/12/2026

Agora dá para registrar as passagens compradas, com o valor pago comparado à média da época e a viagem marcada na Agenda.

- Endpoint POST /v1/passagens/compras ("Comprei"): grava trecho, datas, companhia e valor pago, e pausa a rota. Com naAgenda, cria na Agenda de quem registra um compromisso da ida até a volta
- Endpoint GET /v1/passagens/compras: lista as compras da mais nova para a mais antiga, com a média de 30 dias do trecho no dia da compra (mediaDaEpoca, vazia quando houve poucas buscas)
- Endpoint PUT /v1/passagens/compras/{id}: edita a compra e atualiza o compromisso ligado a ela na Agenda quando o trecho ou as datas mudam. Trocar o trecho também refaz a média da época
- Endpoint DELETE /v1/passagens/compras/{id}: desfaz a compra sem retomar a rota. Com tirarDaAgenda=true, apaga também o compromisso, se for de quem está desfazendo
- Falha na Agenda ao registrar ou editar não perde a compra: a resposta traz falhouNaAgenda, e salvar a edição de novo tenta atualizar o compromisso já criado
- Compras preservadas quando a rota é removida e atualizadas com o novo nome quando ela é renomeada
- Acesso às compras de passagem restrito a ADMIN, como no restante de /v1/passagens
- Migração db/passagens/V4__compras.sql, que cria a tabela passagens.compra: precisa ser aplicada no servidor com docker compose run --rm migrar antes do deploy da API

### 12.16.0 — 24/12/2026

Cada rota do painel de Passagens passa a trazer a faixa de preços dos últimos 30 dias, a primeira ida disponível e por quanto tempo um preço ainda vale.

- Novo campo `trintaDias` em cada rota de GET `/v1/passagens`: `menor`, `maior` e `media` do melhor preço de cada dia nos últimos 30 dias, e `dias` com a quantidade de dias com preço; vem nulo quando não há preço
- Faixa de 30 dias calculada só com trechos e datas da configuração atual da rota e viagens de amanhã em diante, separando os dias no fuso de São Paulo
- Novo campo `primeiraIda` em cada rota: a primeira data de ida de amanhã em diante, nula quando a rota está vencida
- Novo campo `validadeMinutos` em cada rota: por quantos minutos um preço encontrado vale como preço de agora
- Testes unitários e ponta a ponta para a faixa de 30 dias, a primeira ida, a validade do preço e a separação dos dias no fuso de São Paulo

### 12.15.0 — 24/12/2026

O painel de Passagens passa a mostrar só preços que valem para a configuração atual de cada rota, avisa quando o robô não acha preço novo e permite pausar ou retomar uma rota sem reenviar a configuração.

- Migração `db/passagens/V3__preco_confiavel.sql`, que cria a coluna `passagens.rota.precos_desde`: precisa ser aplicada no servidor com `config/flyway/migrar.sh` antes do deploy da API
- Novo endpoint PUT `/v1/passagens/rotas/{id}/ativa` para pausar ou retomar uma rota; não retoma quando todas as datas já passaram
- GET `/v1/passagens` traz só trechos e datas da configuração atual da rota, com viagens de amanhã em diante; histórico de rotas removidas deixa de aparecer
- Novos campos em GET `/v1/passagens`: `recente` (o último preço ainda vale), `buscasDaMedia`, `vencida` em cada rota, `precoAgora` nos alertas, `buscasPorRodada` e `minimoDaMedia`
- Novo aviso `semPrecoDesde`: o robô continua enviando, mas não acha preço novo há mais de 24 horas ou quatro intervalos de busca, o que for maior
- Campo `media` agora considera os últimos 30 dias do par origem e destino e vem nulo com menos de 10 buscas; antes era de todo o histórico do trecho
- Mudar passageiros ou o máximo de escalas recomeça a conta de preços da rota; os preços anteriores continuam guardados, mas deixam de valer no painel
- Edição de rota aceita datas passadas que já estavam nela; datas novas continuam precisando ser depois de hoje

### 12.14.0 — 24/12/2026

Agora dá para pular uma única data de um compromisso que se repete na agenda, sem mexer nas outras.

- Endpoint DELETE /v1/agenda/compromissos/{id}/datas/{data}: tira só essa data da agenda, dos alertas e do Google; as outras continuam. Data que não é da repetição responde 400.
- Exclusão automática do compromisso quando a última data que resta da repetição é pulada.
- Datas puladas mantidas ao editar o compromisso, e trazidas de volta quando a primeira data ou o tipo de repetição muda.
- Validação ao editar: o fim da repetição é recusado se todas as datas até ele já foram puladas.
- Migração V40__compromisso_data_pulada.sql, a aplicar no banco: cria a tabela compromisso_data_pulada e dá as permissões ao usuário casa_app.
- Testes de serviço, contrato, segurança e ponta a ponta para pular datas.

### 12.13.2 — 24/12/2026

Eventos do Google Agenda que duram vários dias agora aparecem na Agenda em todos os dias que ocupam, com o último dia correto.

- Corrigida a consulta GET /v1/agenda: evento do Google de vários dias aparece em qualquer período que toque nos seus dias, e não só quando o primeiro dia está no período
- Último dia dos eventos do Google devolvido no campo `dataFim` do item, no lugar do texto "até dd/MM" no detalhe, que agora traz só o nome do calendário
- Evento do Google com hora e menos de 24 horas de duração fica só no dia em que começa, mesmo que passe da meia-noite
- Evento do Google que dura vários dias e termina à meia-noite não conta mais o dia seguinte
- Evento do Google que vai de meia-noite a meia-noite passa a ser tratado como dia todo, com aviso no dia em vez de uma hora antes
- Novos testes da duração dos eventos, do fuso horário, do aviso só no primeiro dia e da consulta por período

### 12.13.1 — 24/12/2026

Os avisos da agenda no Telegram passam a sair na hora certa e com o texto correto mesmo quando atrasam, e compromissos feitos que são remarcados voltam a ficar em aberto.

- Corrigido o aviso de compromisso marcado ou editado depois do horário do alerta escolhido: vale o próximo alerta ainda à frente (no dia, 1 h antes ou na hora) e, se não houver nenhum, nada é enviado
- Corrigido o texto dos avisos com mais de 10 minutos de atraso: dizem "Hoje" ou "Amanhã" conforme o momento do envio, em vez de "Agora" ou "Daqui a 1 h"
- Aviso enviado depois do horário do item agora sai como "Já passou: … (aviso atrasado)"
- Corrigido o aviso do dia das consultas com hora marcada antes das 9h: sai 1 h antes da consulta, e não mais às 8h
- Compromisso feito volta a ficar em aberto quando a data, o último dia ou a hora muda e ele ainda vai acontecer; se o novo horário já passou, continua feito
- Compromisso feito que passa a se repetir volta a ficar em aberto

### 12.13.0 — 23/12/2026

A Geração solar passa a informar a economia em reais e quanto do custo do sistema já voltou, com a previsão de meses para se pagar.

- Endpoint GET /v1/geracao-solar/retorno (ano e mês, só ADMIN) com os kWh e a economia do mês, do ano e desde a instalação, pela tarifa do usuário, além da geração do mesmo mês no ano anterior
- Cálculo da fração do custo já devolvida e dos meses que faltam para o sistema se pagar, pela média dos últimos 12 meses completos; sem tarifa a economia vem vazia e sem custo o retorno vem vazio
- Endpoints GET e PUT /v1/geracao-solar/sistema (só ADMIN) para consultar e gravar o custo e a data da instalação; enviar vazio apaga o cadastro
- Validação do cadastro: custo maior que zero e até 9999999999.99, arredondado para 2 casas, e data da instalação a partir de 2000 e não no futuro
- Início da conta sem data de instalação definido pelo primeiro mês com geração, olhando no máximo 10 anos do histórico
- Migração de banco V39__sistema_solar.sql, a aplicar no servidor: cria a tabela sistema_solar (linha única) e dá as permissões ao usuário casa_app
- Testes do cálculo do retorno, do cadastro, do contrato dos endpoints e do acesso só para ADMIN

### 12.12.0 — 23/12/2026

O sistema passa a conferir a saúde da geração solar e avisa os administradores no Telegram quando há algo errado.

- Endpoint GET /v1/geracao-solar/saude, só para administradores, com a situação (OK, ATENCAO ou PROBLEMA), os alertas e a última leitura do inversor
- Alertas urgentes quando o inversor fica mais de 60 minutos sem mandar dados entre 9h e 16h ou quando a geração de ontem ficou abaixo de 0,5 kWh
- Alertas de atenção quando os painéis passam 3 dias abaixo de 40% do normal (mediana dos 30 dias anteriores) ou quando os dois medidores divergem mais de 15% por 2 dias seguidos
- Aviso no Telegram para os administradores, com verificação a cada 15 minutos (ajustável em geracao.aviso-cron), sem repetir enquanto o mesmo problema continua
- Nova variável de ambiente opcional HA_SENSOR_ENERGIA_CONFERENCIA, com valor padrão, para escolher o sensor do segundo medidor no Home Assistant
- Corrigido o total por dia da geração: um dia passado em que o sensor só repetiu o total da véspera agora conta como zero

### 12.11.0 — 23/12/2026

Os marcos de uma fase do Crescimento que já passou podem ser marcados de uma só vez, sem precisar inventar a data de cada um.

- Endpoint `POST /v1/crescimento/criancas/{criancaId}/marcos/fases/{faixaId}`: marca sem data os marcos que faltam de uma fase que já passou, mantém os já registrados e devolve os marcos atualizados. Só responsáveis; fase atual ou futura é recusada (400) e fase desconhecida dá 404
- Marcos atingidos podem ficar sem data: nesse caso `atingidoEm` e `idadeAoAtingir` vêm nulos na resposta
- Corrigida a edição de um marco já registrado sem informar a data: ele mantém a data que tinha (ou continua sem data), em vez de passar para hoje. Marco novo sem data continua usando hoje
- Corrigida a fase atual depois dos 3 anos: `faixaAtualId` vem nulo e todas as fases contam como passadas, inclusive a última, cujos marcos sem registro entram em `marcosAtencao`
- Datas no formato brasileiro (dd/mm/aaaa) no alerta de medida que cruzou duas linhas de percentil
- Migração `db/crescimento/V11__marco_sem_data.sql`: `crescimento.marco_atingido.atingido_em` passa a ser opcional. Aplicar no servidor antes do deploy, com `docker compose run --rm migrar`

### 12.10.0 — 23/12/2026

O Crescimento passa a ter consultas marcadas, com data, hora e profissional, ligadas ao diário e à agenda, e uma lista de perguntas para levar a elas.

- Novas consultas marcadas em `/v1/crescimento/criancas/{criancaId}/consultas`: `GET` lista as que ainda não têm registro no diário (inclusive as que já passaram), `POST` marca, `PUT` e `DELETE /{id}` remarcam e desmarcam; de hoje até 2 anos à frente, sem repetir dia e horário, e só responsáveis alteram
- Nova lista de perguntas para a consulta em `/v1/crescimento/criancas/{criancaId}/perguntas` (`GET`, `POST`, `PUT` e `DELETE /{id}`), com até 300 caracteres e marcação de já feita
- Novo campo opcional `consultaMarcadaId` no registro do diário do tipo CONSULTA: fecha a consulta marcada, que volta a ficar aberta se o registro for excluído ou deixar de ser consulta
- Retorno informado no diário passa a criar uma consulta marcada, que acompanha a mudança ou a retirada da data e não duplica se já houver consulta no dia
- Resumo da criança com os novos campos `horaDaProximaConsulta` e `consultaSemRegistro` (a consulta mais antiga que passou sem registro); `proximaConsulta` agora vem das consultas marcadas
- Agenda mostra todas as consultas marcadas, com hora, profissional e situação de realizada, e link para a aba `consultas` do Crescimento; o aviso no Telegram inclui a hora
- Migração `V10__consultas.sql`, a aplicar no banco: cria as tabelas `crescimento.consulta_marcada` e `crescimento.pergunta_consulta` e copia do diário os retornos ainda em aberto, futuros ou dos últimos 60 dias

### 12.9.0 — 23/12/2026

A carteira de vacinas passa a seguir o calendário do SUS de 2026 até os 6 anos, recalcula as datas pelo intervalo desde a dose anterior e avisa 7 dias antes de cada vacina.

- Catálogo de vacinas atualizado para o Calendário Nacional de 2026 (`pni-2026.10`), agora até os 6 anos, com o 2º reforço da VIP aos 4 anos e as doses anuais da gripe dos 18 aos 66 meses
- Data prevista de cada dose calculada pela idade e pelo intervalo mínimo desde a dose anterior: dose tomada com atraso empurra as seguintes
- Idade máxima por dose nas vacinas que têm limite (antes só no rotavírus, cujos prazos também mudaram); depois dela a dose aparece como `PRAZO_ENCERRADO`
- Novos campos `explicacao` e `aguardaAnterior` nas doses devolvidas pela API: de onde vem a data e se a dose ainda depende de uma anterior vencida sem registro
- Doses que aguardam a anterior deixam de contar como pendentes, de definir a próxima data e de aparecer na agenda
- Vacina da gripe registrada em "Outras vacinas" passa a ocupar a dose de gripe correspondente da carteira, por ordem de data
- Novo aviso no Telegram 7 dias antes da vacina, às 8h e com a data, além do aviso no dia
- Agenda do Crescimento separa as vacinas atrasadas das de tomar agora e só marca como atrasada depois de 30 dias da data prevista

### 12.8.0 — 23/12/2026

Os cuidados dos carros passam a guardar o histórico de todas as vezes em que foram feitos, com o valor gasto, e a ficha do carro ganha o link do manual.

- Histórico em cada cuidado do carro: `GET /v1/veiculos` traz a lista `feitos` (data e valor opcional, a mais recente primeiro), e `feitoEm` passa a ser a data mais recente dessa lista
- Endpoint `POST /v1/veiculos/{id}/cuidados/{cuidadoId}/feito` aceita também `feitoEm` (hoje, se não vier) e `valor`, ambos opcionais
- Endpoint `POST /v1/veiculos/{id}/cuidados/{cuidadoId}/feitos` para incluir uma vez antiga no histórico, sem mudar a próxima
- Endpoints `PUT` e `DELETE /v1/veiculos/{id}/cuidados/{cuidadoId}/feitos/{feitoId}` para corrigir ou apagar um registro do histórico
- Validação dos registros: data futura, valor negativo ou com mais de duas casas decimais são recusados com erro 400
- Exclusão de um cuidado apaga também o histórico dele
- Novo campo `manualUrl` na ficha do carro, com o link do manual (só endereços http ou https, até 500 letras)
- Migração `V38__gastos_dos_cuidados.sql`, a aplicar no banco: cria a tabela `monitoramento.veiculo_cuidado_feito`, copia para ela as datas de `feito_em` já registradas e adiciona a coluna `manual_url` em `monitoramento.veiculo`

### 12.7.0 — 23/12/2026

Os carros passam a ter cuidados com vencimento (IPVA, licenciamento, seguro, revisão e outros) e registro de quilometragem, com avisos no Telegram e na agenda de quem administra.

- Novos cuidados do carro, só para ADMIN: POST /v1/veiculos/{id}/cuidados, PUT e DELETE /v1/veiculos/{id}/cuidados/{cuidadoId} e POST /v1/veiculos/{id}/cuidados/{cuidadoId}/feito, que guarda a data de hoje e quando vence de novo
- Revisão pode vencer por data, por quilometragem ou pelos dois, com previsão do dia em que o carro chega à próxima quilometragem pela média de uso
- Registro de quilometragem com data em POST /v1/veiculos/{id}/quilometragens, que não aceita valor menor que o último, e DELETE /v1/veiculos/{id}/quilometragens/{registroId} para apagar só o último registro
- GET /v1/veiculos agora traz a última quilometragem, a média por mês e os cuidados com a situação de cada um (EM_DIA, PROXIMO, VENCIDO ou SEM_PROXIMA); mudar a quilometragem na ficha técnica cria um registro novo
- Avisos no Telegram para administradores 30 dias antes, 7 dias antes e no dia do vencimento, e também quando a revisão está perto ou passou da quilometragem
- Cuidados com data aparecem na agenda de quem administra, com o novo tipo CUIDADO, link para /carros e cor própria no Google Agenda
- Exclusão do carro passa a apagar também os cuidados e as quilometragens dele; o histórico de valores da FIPE continua guardado
- Migração de banco V37__cuidados_do_veiculo.sql, a aplicar no servidor: cria as tabelas monitoramento.veiculo_cuidado e monitoramento.veiculo_quilometragem e copia a quilometragem já cadastrada, sem data

### 12.6.0 — 23/12/2026

O ar-condicionado agora pode ser programado para desligar sozinho e avisa quando não desliga na hora ou fica ligado além do limite escolhido.

- Endpoint PUT /v1/ar-condicionado/desligar-em: programa o desligamento de um ar ligado para daqui a 1, 2, 4 ou 8 horas; `horas` null cancela. Programar exige o monitoramento ligado (`MONITOR_HABILITADO`)
- Endpoint PUT /v1/ar-condicionado/limite-ligado: define o aviso para o ar que passar de 4, 6, 8, 10, 12, 16 ou 20 horas ligado; `horas` null não avisa
- Verificação a cada minuto dos desligamentos programados, com novas tentativas por 10 minutos se o ar não obedecer; a programação é encerrada quando o ar aparece desligado
- Novo alerta crítico NAO_DESLIGOU, quando o ar não desliga na hora programada, e novo aviso LIGADO_DEMAIS, que não aparece se já houver desligamento programado
- Avisos no Telegram dos administradores também para NAO_DESLIGOU e LIGADO_DEMAIS, sem repetir o de ligado demais após queda de conexão ou falta de leitura
- Campos `desligaEm`, `naoDesligouEm` e `limiteLigadoHoras` em cada aparelho de GET /v1/ar-condicionado
- Nova tabela `ar_condicionado_programacao` no banco do monitoramento, criada automaticamente pela aplicação
- Nova configuração opcional `ar-condicionado.desligar-cron` para a frequência da verificação (padrão: a cada minuto)

### 12.5.0 — 23/12/2026

Agora é possível consultar quanto do consumo de cada ar-condicionado cabe na geração solar da mesma hora.

- Novo endpoint GET /v1/ar-condicionado/sol, só para administrador: por aparelho, o consumo (`kwh`) e a parte que cabe na geração solar da mesma hora (`kwhComSol`). Aceita `de` e `ate` (padrão: últimos 30 dias)
- Geração de cada hora dividida entre os ares pelo consumo de cada um; `kwhComSol` é o máximo possível, porque o resto da casa usa a mesma geração
- Consideradas só as horas com geração registrada no Home Assistant: a noite conta com geração zero e a hora atual, ainda aberta, fica de fora
- Intervalo invertido ou com mais de 366 dias responde 400; banco do monitoramento ou histórico do Home Assistant indisponível responde 503
- Testes unitários, de contrato, de permissão de acesso e e2e do cruzamento entre consumo e geração

### 12.4.0 — 22/12/2026

O monitoramento do ar-condicionado passa a avisar quando um aparelho fica sem conexão e a informar os minutos em que a medição de potência faltou.

- Novo alerta `SEM_CONEXAO` (nível aviso) quando o ar fica 15 minutos ou mais sem conexão com o Home Assistant; não é enviado ao Telegram
- Novo campo `minutosSemConexao` em GET /v1/ar-condicionado, com os minutos sem conexão até agora (0 = conectado); 3 minutos ou mais sem leituras recomeçam a contagem
- Novo campo `desdeAntes` em GET /v1/ar-condicionado, que indica quando o estado atual já vinha de antes das leituras consultadas
- Corrigido o campo `desde`: uma queda de conexão no meio não conta mais como mudança de estado e, com o ar sem conexão, ele mostra o início da queda
- Novo campo `minutosSemPotencia` nos resumos de GET /v1/ar-condicionado/dias e /v1/ar-condicionado/dia, com os minutos em que a potência não veio, sem contar os de ar desligado
- Testes unitários, de contrato e e2e para quedas de conexão, falta de leituras e minutos sem potência

### 12.3.0 — 22/12/2026

As categorias de contas e compras agora podem ser listadas e classificadas pelo grupo do orçamento na regra 50/30/20.

- Novo endpoint GET /v1/categorias: lista as categorias em ordem de nome, cada uma com o seu grupo no orçamento (vazio = sem classificação). Disponível para qualquer usuário com login
- Novo endpoint PUT /v1/categorias/{id}/grupo, só para administrador: classifica a categoria como ESSENCIAL ou ESTILO_DE_VIDA; enviar o grupo vazio (null) remove a classificação. Grupo desconhecido responde 400 e categoria inexistente, 404
- Migração de banco V36__categoria_grupo_orcamento.sql, a ser aplicada no servidor com `docker compose run --rm migrar` antes do deploy da API, porque a nova versão já lê a coluna: cria categorias.grupo_orcamento e a restrição categorias_grupo_orcamento_valido, que só aceita os dois grupos. As categorias existentes ficam sem classificação
- Testes do serviço, do contrato dos endpoints, das permissões de acesso e e2e da classificação das categorias

### 12.2.0 — 22/12/2026

Agora é possível consultar, de uma só vez, a fatura não paga mais antiga de cada cartão, com total e vencimento.

- Novo endpoint GET /v1/cartoes/faturas-em-aberto, com a fatura não paga mais antiga de cada cartão: ano, mês, total somando todas as pessoas e dia de vencimento (vazio se o cartão não tiver vencimento)
- Consideradas as faturas a partir de 12 meses atrás; fatura zerada ou com crédito não conta, e cartão sem fatura em aberto não aparece na lista
- Testes unitários, de permissão de acesso e e2e cobrindo a passagem para a fatura seguinte após o pagamento, meses curtos e o limite de 12 meses

### 12.1.0 — 22/12/2026

As compras no cartão passam a cair na fatura certa conforme o dia de fechamento do cartão, e também dá para escolher o mês da primeira fatura.

- Novo campo opcional `diaFechamento` (1 a 31) no cadastro, na edição e na listagem de cartões (`/v1/cartoes`).
- Fatura da 1ª parcela calculada pelos dias de fechamento e de vencimento do cartão: compra feita no dia do fechamento ou depois vai para a fatura seguinte; sem um dos dois dias, continua no mês seguinte ao da compra.
- Novo campo opcional `primeiraFatura` (aaaa-mm) em POST e PUT `/v1/compras`, para escolher a fatura do mês da compra até 3 meses depois.
- Edição de compra sem `primeiraFatura` mantém a fatura atual e só a recalcula se a data ou o cartão mudar; cadastrar o fechamento num cartão não muda as compras já lançadas.
- Campo `primeiraFatura` incluído nas respostas de compras e de parcelas.
- GET `/v1/filtros/tipos-lancamento` passa a trazer também `diaFechamento` e `diaVencimento` de cada cartão.
- Migração de banco `V35__fatura_pelo_fechamento.sql`, a ser aplicada no servidor: cria `tipo_lancamento.dia_fechamento` e `compra.primeira_fatura` e preenche a fatura das compras existentes pelo mês da 1ª parcela, sem alterar as parcelas.

### 12.0.0 — 22/12/2026

A situação de pagamento das faturas passa a ser por cartão, a mesma em Finanças, Cartões e Agenda, em vez de uma marcação única por pessoa no mês.

- Removidos os endpoints GET e PUT /v1/faturas/{ano}/{mes} (quebra de compatibilidade): quem os usa precisa passar para os novos endpoints abaixo.
- Novo endpoint GET /v1/faturas?pessoaId=&de=&ate=, com uma fatura por cartão e mês em que a pessoa tem parcela: vencimento, total só dela, situação e data do pagamento (até 36 meses por consulta).
- Novo endpoint PUT /v1/faturas/{ano}/{mes}/cartoes/{cartaoId}, que marca a fatura do cartão inteiro como paga ou não paga, com efeito também em Cartões.
- Restrição na marcação por esse endpoint: quem não é administrador só marca cartão em que tem parcela no mês; nos demais casos a resposta é 404.
- Corrigida a Agenda: pagar a fatura de um cartão não conclui mais as faturas dos outros cartões da pessoa no mesmo mês.
- Migração de banco V34__fatura_paga_por_cartao.sql, a aplicar no servidor: copia as marcações de fatura_paga para cartao_fatura_paga, mantendo as que já existem por cartão e usando a data mais antiga quando mais de uma pessoa marcou o mês.
- Tabela fatura_paga deixa de ser usada pela API, mas não é apagada pela migração.

### 11.0.0 — 22/12/2026

Remove do diário do Crescimento o endpoint que marcava uma consulta de retorno como realizada.

- Removido o endpoint POST /v1/crescimento/criancas/{criancaId}/retornos/{data}/realizado: quem ainda o chama deixa de ser atendido (quebra de compatibilidade)
- Removidos o método do serviço, a consulta do repositório e a documentação Swagger que só atendiam esse endpoint
- Mantido o filtro de retornos já marcados como realizados: eles continuam fora da próxima consulta e da busca de retornos por período
- Removidos os testes do endpoint e da marcação de retorno, incluindo a classe DiarioControllerTest e dois cenários de RegistroTest
- Sem migração de banco nem configuração nova para aplicar no servidor

### 10.1.18 — 20/12/2026

A documentação Swagger dos endpoints saiu dos controllers e foi para interfaces próprias. Os endpoints e o comportamento da API continuam iguais.

- Anotações Swagger (@Tag, @Operation e afins) movidas dos controllers para novas interfaces *ControllerDoc, uma por controller
- Controllers da Agenda, Ar-condicionado, Autenticação, Cartões, Compras, Contas, Despesas, Faturas, Filtros, Geração, Tarifa de energia, Internet, Orçamento do cartão, Passagens, Pessoas, Pi-hole, Preços, Renda, Servidor, Veículos, Ventilação e Erros da tela passam a implementar a sua interface de documentação
- Controllers do Crescimento (Agenda, Álbum, Criança, Diário, Exame, Família, Foto, Marco, Medição e Vacina) reorganizados do mesmo jeito
- Refatoração sem mudança de rotas, contratos ou textos da documentação da API

### 10.1.17 — 20/12/2026

Refatoração interna da API: funções que devolviam null passam a devolver Optional e há novos testes, sem mudança de comportamento para quem usa o sistema.

- Conversores do Pi-hole (horários de consultas, aparelhos, listas, domínios, mensagens e banco de consultas) passam a ler datas como Optional, com o mesmo resultado nas respostas
- Ar-condicionado: o cálculo de kWh e a limpeza do nome do aparelho passam a usar Optional
- Saúde do Servidor e Internet: a leitura da data "lidoEm" e a verificação de leitura desatualizada passam a usar Optional, e o caminho em mapas do JSON foi simplificado
- Processos do servidor: o nome do container (nome conhecido ou id curto) passa a usar Optional
- Veículos: a limpeza de textos, a placa e o nome obrigatório passam a usar Optional, com a mesma mensagem de erro
- Filtros de compras: a consulta base das parcelas foi renomeada e passou para o topo da classe, e a remoção da tabela amostra_container (que já existia) foi para um método com nome próprio
- Novos testes: caminho em mapas do LeitorHost, nome do container dos processos e recusa de veículo com nome em branco

### 10.1.16 — 20/12/2026

Refatoração interna da API para deixar o código mais limpo. Nenhum endpoint muda e nada novo precisa ser aplicado no servidor.

- Separadas em classes próprias as regras de Contas: período da conta e lançamentos que faltam.
- Reorganizados os serviços do Crescimento: as regras e a resposta do registro do diário, os endereços e a limpeza de arquivos das fotos e o cálculo do ganho de peso ficaram em classes próprias.
- Dividido o serviço do Pi-hole em partes menores: enums próprios (EstadoBloqueio, TipoDominio, FormaDominio, TipoLista, SituacaoLista), corpos das requisições, leitura do JSON e leituras em paralelo.
- Reestruturada a coleta da Saúde do Servidor: leitura dos arquivos do sistema, frequências da CPU, acessos VPN, consultas do host e do servidor, montagem do agora e dos discos e novos eventos ficaram em classes separadas.
- Separadas na Internet as consultas e o histórico de velocidade, e em Passagens a rota configurada.
- Feitos ajustes de limpeza em Agenda, Ar-condicionado, Ventilação, Filtros e tabelas do monitor.
- Atualizados os testes para a nova estrutura e criado o teste ArquivosDoSistemaTest.

### 10.1.15 — 18/12/2026

Adiciona ao build a medição da cobertura de testes, sem mudar nada no funcionamento da API.

- Incluído o plugin jacoco-maven-plugin no pom.xml: o agente é preparado antes dos testes e o relatório de cobertura sai na fase verify (target/site/jacoco).

### 10.1.14 — 18/12/2026

Erros técnicos de argumento inválido deixam de virar 400 com a mensagem interna e passam a responder 500 genérico, e a consulta FIPE recusa valor zerado.

- Removido o tratamento de IllegalArgumentException como 400 no ApiExceptionHandler: agora esse erro cai no 500 genérico ("Erro inesperado. Tente novamente.") sem expor a mensagem interna; regras de negócio continuam respondendo 400 pela RegraDeNegocioException
- Corrigida a conversão do valor da tabela FIPE: valor zerado ou negativo (ex.: "R$ 0,00") passa a ser rejeitado, e a consulta responde 503 com "A tabela FIPE respondeu num formato inesperado" em vez de gravar valor zero no histórico
- Novos testes do 500 para erro técnico de argumento, do valor FIPE zerado na conversão e da consulta FIPE com preço zero

### 10.1.13 — 18/12/2026

Abrir as fotos do Crescimento sem estar logado agora responde 401 (não autenticado), com a mensagem pedindo login.

- Corrigido o código HTTP de POST /v1/crescimento/fotos/sessao: sem cabeçalho Bearer, com token ilegível ou com token sem vencimento, a resposta agora é 401 em vez de erro de requisição inválida
- Nova exceção NaoAutenticadoException, tratada no CrescimentoExceptionHandler como 401, com a mensagem "Entre no sistema para ver as fotos"
- Novos testes do FotoController para os três casos sem login e do tratamento do 401 no CrescimentoExceptionHandler

### 10.1.12 — 18/12/2026

Refatoração interna para deixar o código mais limpo. As entidades passam a validar os próprios dados e o monitor do servidor foi dividido em classes menores. A API e o banco não mudam.

- Removidos os setters públicos das entidades (Carro, Compra, Conta, ContaLancamento, Pessoa, RendaMensal, FaturaPaga e Crescimento). Agora elas mudam por métodos de domínio e fábricas, como Crianca.nova/alterarDados/trocarFoto, Medicao.registrar e VacinaAplicada.registrarAplicacao
- Crescimento: as regras de criança, diário, exame, família, foto, marco, medição e vacina saíram dos services e foram para as próprias entidades. Novo record ConteudoDoRegistro para os dados do registro do diário
- Saúde do Servidor: o acesso às tabelas amostra_host e evento_host saiu do ServidorRepository e foi para o novo HostRepository. O DDL continua o mesmo e nenhuma migração é necessária
- Saúde do Servidor: a leitura do host foi dividida nas classes FormatoProc, LeituraSmart e ColunasDoMonitor, e EventosHost, LeitorSistema e LeitorProcessos foram simplificados
- Ajustes internos em InternetService, LeitorInternet e ConfiguracaoDaRota (passageiros agrupados num record)
- Novos testes de unidade para Registro, Exame, Foto, Medicao, VacinaAplicada, LeitorHost e VentilacaoService
- Novos utilitários de teste Entidades e RelogioQueAvanca, e testes existentes adaptados à nova forma de montar as entidades

### 10.1.11 — 17/12/2026

As regras de negócio da API agora usam uma exceção própria e continuam respondendo 400 com a mesma mensagem, sem mudar o que o usuário vê.

- Nova exceção RegraDeNegocioException e utilitário Regra (exigir, exigirTexto, exigirInformado) em comum, no lugar de IllegalArgumentException e Assert do Spring nos serviços
- Tratamento da RegraDeNegocioException adicionado ao ApiExceptionHandler e ao CrescimentoExceptionHandler, que continuam respondendo HTTP 400 com a mensagem da regra
- Refatorados os serviços de agenda/Google, ar-condicionado, compras, cartões, contas, despesas, fatura, geração solar, internet, orçamento, passagens, pessoas, Pi-hole, preços, renda, servidor, veículos/FIPE e ventilação
- Refatorados os serviços do Crescimento (criança, diário, exame, família, foto, marco, medição e vacina), com uma RegraDeNegocioException própria do módulo
- Testes atualizados para a nova exceção e novos testes RegraTest e CrescimentoExceptionHandlerTest

### 10.1.10 — 17/12/2026

As medições, os registros do diário, o álbum e os exames do Crescimento agora são validados já na entrada da API, com as mesmas mensagens de erro de antes.

- Validação passada para os DTOs MedicaoInput, RegistroInput, AlbumInput e ExameInput, com @Valid nos endpoints de criar e alterar medições, registros, álbum (PUT /album/{chave} e POST /album/especiais) e exames.
- Regras mantidas: data obrigatória e sem datas futuras, faixas de peso (0,3–80 kg), comprimento (20–200 cm) e perímetro cefálico (18–65 cm), e limites de tamanho para texto (3000), profissional (80), nome do momento (50), nome do exame (120) e observação (1000).
- Espaços no começo e no fim dos campos de texto passam a ser removidos no próprio DTO, antes da validação.
- Envio de exame (POST /exames) passa a receber titulo, data e observacao num ExameInput via @ModelAttribute; o contrato multipart continua o mesmo.
- Paginação da linha do tempo validada no controller: pagina a partir de 0 e tamanho de 1 a 100.
- Tratador de erros de validação passa a responder "Valor inválido para <campo>: <valor>" quando um valor não pode ser convertido (ex.: data fora do formato AAAA-MM-DD).
- Novos testes de validação para MedicaoInput, RegistroInput, AlbumInput e ExameInput e novos testes de contrato confirmando que os pedidos inválidos levam 400 sem chegar ao serviço; testes antigos ajustados.

### 10.1.9 — 17/12/2026

As rotas de passagens agora são validadas já na entrada da API, com as mesmas regras e mensagens de antes.

- Validação de POST /v1/passagens/rotas e PUT /v1/passagens/rotas/{id} movida para o DTO RotaPassagemInput com Bean Validation (@Valid); dados inválidos dão 400 antes de chegar ao serviço
- Regras levadas para o DTO: nome obrigatório de até 80 letras, no máximo 20 datas, ida obrigatória e depois de hoje, início e fim do período obrigatórios e com fim depois de hoje
- Faixas numéricas também no DTO: preço-alvo, máximo de escalas, queda para alerta (%), adultos, crianças, bebês, intervalo entre idas e dias da semana (de 0 a 6)
- Nome da rota normalizado no próprio DTO, sem espaços nas pontas nem espaços repetidos
- ConfiguracaoDaRota e RotasPassagemService simplificados: o relógio saiu deles e ficaram só as regras que cruzam campos (volta antes da ida, origem igual ao destino, total de passageiros, tamanho do período)
- Novos testes do DTO de rota e dos endpoints de passagens; utilitário de testes ValidadorComRelogio movido para o pacote comum

### 10.1.8 — 17/12/2026

A validação dos compromissos da Minha Agenda passa a ser feita no DTO, com Bean Validation, e dados inválidos são recusados com 400 antes de chegar ao serviço.

- Validação do CompromissoInput levada para o DTO com Bean Validation: título obrigatório (até 100 caracteres), data obrigatória, local até 120 e observação até 1000 caracteres, com as mesmas mensagens de antes
- Espaços em volta do título, do local e da observação agora são removidos no próprio DTO
- @Valid aplicado em POST /v1/agenda/compromissos e PUT /v1/agenda/compromissos/{id}: dado inválido volta 400 sem chamar o serviço
- Removidas do MinhaAgendaService as checagens que repetiam a validação (título, data, tamanhos, período e configuração nulos); local e observação em branco continuam gravados como nulos
- Novo teste CompromissoInputTest e testes de contrato da Agenda em ContratoEndpointsTest (corpo inválido, período sem de/ate e configuração sem corpo)

### 10.1.7 — 17/12/2026

As entradas do Crescimento (família, membros, criança, marcos e vacinas) agora são validadas já na chegada da requisição, com as mesmas mensagens de antes, e a data de hoje segue o fuso da casa.

- Validação com Bean Validation nos DTOs NovaFamilia e NovoMembro: nome obrigatório de até 80 caracteres, usuário e papel obrigatórios em POST /v1/crescimento/familias e PUT /v1/crescimento/familias/{familiaId}/membros
- Validação no CriancaInput: nome obrigatório de até 60 caracteres, nascimento obrigatório e sem data futura, sexo obrigatório e faixas para idade gestacional, peso, comprimento e perímetro cefálico ao nascer (POST /v1/crescimento/familias/{familiaId}/criancas e PUT /v1/crescimento/criancas/{id})
- Validação no MarcoInput: data sem ser no futuro e anotação de até 500 caracteres; sem corpo continua valendo a data de hoje
- Validação no VacinaInput e no VacinaExtraInput: data sem ser no futuro, lote de até 40, local de até 80 e nome da vacina extra obrigatório de até 80 caracteres
- Espaços no começo e no fim de nome, anotação, lote e local passam a ser removidos no próprio DTO
- Validação de datas (@PastOrPresent) passa a usar o relógio da aplicação no fuso da casa, por meio de um ValidationConfigurationCustomizer no RelogioConfig
- Regras repetidas removidas dos services de família, criança, marco e vacina; as regras que dependem do banco, como data anterior ao nascimento e usuário inexistente, continuam no service
- Novos testes dos DTOs, do relógio na validação e dos contratos dos endpoints do Crescimento (resposta 400 sem chamar o service)

### 10.1.6 — 17/12/2026

A leitura da ventilação enviada pelo Home Assistant agora é validada na entrada da API, com a mesma mensagem de erro de antes.

- Validação do campo "tomada" no POST /v1/servidor/ventilacao movida para o DTO VentilacaoResponse.Leitura com Bean Validation (@NotNull e @Pattern on|off|unavailable|unknown)
- Leitura sem tomada ou com estado desconhecido agora responde 400 antes de chegar ao serviço, com a mesma mensagem "tomada deve ser um de [on, off, unavailable, unknown]"
- Removida do VentilacaoService a checagem manual com Assert e a constante ESTADOS
- Novos testes: LeituraDaVentilacaoTest (estados aceitos e recusados, inclusive vazio, maiúsculas e espaços) e casos de contrato do endpoint em ContratoEndpointsTest

### 10.1.5 — 17/12/2026

Os endpoints do ar-condicionado agora validam aparelho, ação e potência da etiqueta já na entrada com Bean Validation, e recusam envios inválidos antes de chegar ao serviço ou ao Home Assistant.

- Validação do POST /v1/ar-condicionado passada para o DTO Envio/Leitura: lista de aparelhos obrigatória, nenhuma leitura nula e aparelho no formato climate.xxx do Home Assistant
- Validação do PUT /v1/ar-condicionado/potencia-nominal passada para o DTO PotenciaNominal: aparelho climate.* e potência entre 100 e 20.000 W (null continua apagando)
- Validação do POST /v1/ar-condicionado/comando passada para o DTO Comando: aparelho climate.* e ação obrigatória (LIGAR, DESLIGAR, TEMPERATURA ou MODO)
- Removidas as checagens repetidas em ArCondicionadoService e ControleDoAr; as mensagens de erro 400 continuam as mesmas
- Novos testes ArCondicionadoDtosTest e testes de contrato garantindo que envios inválidos dão 400 sem chamar o serviço nem o Home Assistant

### 10.1.4 — 17/12/2026

O cadastro e a alteração de pessoas agora validam nome e e-mail obrigatórios na entrada da API, com Bean Validation, antes de chegar à regra de negócio.

- Campos nome e e-mail do PessoaInput validados com @NotBlank: ausentes ou em branco retornam 400 com a mensagem "O nome é obrigatório" / "O e-mail é obrigatório"
- Validação ativada com @Valid nos endpoints POST /v1/pessoas e PUT /v1/pessoas/{id}
- Removidas do PessoaService as checagens manuais de dados nulos, nome e e-mail, que agora ficam no DTO
- Senha vazia continua permitida na alteração para manter a senha atual
- Novos testes: PessoaInputTest para as regras do DTO e casos de 400 em ContratoEndpointsTest que confirmam que o serviço não é chamado

### 10.1.3 — 17/12/2026

A gravação da situação da fatura agora recusa com erro 400 os pedidos que não dizem se a fatura está paga.

- Endpoint PUT /v1/faturas/{ano}/{mes} agora valida o corpo com Bean Validation: o campo "paga" é obrigatório e, se faltar, a resposta é 400 com a mensagem "Informe se a fatura está paga", sem chamar o serviço
- Campo "paga" de FaturaInput passou de boolean para Boolean com @NotNull e aparece como obrigatório no Swagger: antes, quando ele não vinha, era tratado como false
- Removida do FaturaService a checagem manual de corpo nulo, agora coberta pela validação do DTO
- Novos testes de FaturaInput e do contrato do endpoint para a fatura enviada sem o campo "paga"

### 10.1.2 — 17/12/2026

As contas agora têm os campos obrigatórios validados logo na entrada da API, que devolve 400 com a mensagem do problema antes de chegar ao serviço.

- Bean Validation (@Valid) nos endpoints POST /v1/contas, PUT /v1/contas/{id}, POST /v1/contas/{id}/antecipacao e PATCH /v1/contas/lancamentos/{id}
- ContaInput valida pessoa, descrição (obrigatória, até 120 caracteres), tipo, valor maior que zero, dia do vencimento de 1 a 31, competenciaInicio obrigatória e juros não negativos
- Espaços no começo e no fim da descrição da conta passam a ser removidos antes da validação
- AntecipacaoInput exige a quantidade de parcelas e, quando o valor pago vem preenchido, ele precisa ser maior que zero
- LancamentoInput recusa valor zero ou negativo
- Removidas do ContaService as checagens de nulo que a validação do DTO passou a fazer; a mensagem "O valor deve ser maior que zero" virou uma constante reaproveitada
- Novos testes de validação dos DTOs (EntradasDaContaTest) e de contrato dos endpoints de contas para os casos de 400

### 10.1.1 — 17/12/2026

As validações de compras e cartões passaram para o Bean Validation nos controllers, então dados inválidos voltam 400 com as mesmas mensagens antes de chegar ao serviço.

- Validação de entrada com @Valid em POST/PUT /v1/compras, POST/PUT /v1/cartoes e PUT /v1/cartoes/{id}/faturas/{ano}/{mes}
- Campos obrigatórios e limites da compra (nome do produto, valor até ±9.999.999.999.999,99, data, parcelas de 1 a 120, pessoa, cartão e categoria) passados para anotações no CompraInput
- Nome do cartão (obrigatório, até 60 caracteres e sem espaços nas pontas), dia de vencimento de 1 a 31 e campo "paga" da fatura validados por anotações no CartaoDtos
- Mantidas no serviço só as regras de negócio: valor diferente de zero, até 2 casas decimais, parcela sem valor zerado, lista de pessoas válida e nome de cartão sem repetição
- Removidas as validações manuais que ficaram duplicadas no CartaoService e no CompraService
- Novos testes do contrato HTTP (400 sem chamar o serviço) e das anotações (CartaoDtosTest e CompraInputTest)

### 10.1.0 — 15/12/2026

Agora dá para controlar os ares-condicionados pela API: ligar, desligar, ajustar a temperatura e trocar o modo pelo Home Assistant.

- Novo endpoint POST /v1/ar-condicionado/comando com as ações LIGAR, DESLIGAR, TEMPERATURA (de 16 a 30 °C) e MODO (cool, heat, dry, fan_only, heat_cool ou auto), enviadas aos serviços climate.* da API REST do Home Assistant
- Responde 204 quando o comando é enviado, 400 quando o comando é inválido ou o ar não aceita, e 503 quando o Home Assistant está fora do ar, sem configuração ou recusa o token; a tela vê o resultado na próxima leitura (até 1 minuto)
- Aceita só aparelhos climate.*; a chave de integração e usuários sem permissão sobre os ares recebem 403
- Novas variáveis de ambiente opcionais HA_URL e HA_TOKEN (home-assistant.url e home-assistant.token); sem elas o resto funciona normalmente e só o envio de comandos fica desligado (503). Para usar, configure as duas no servidor
- Testes novos do envio ao Home Assistant, das validações, dos erros e das permissões do endpoint

### 10.0.2 — 15/12/2026

Os testes e2e passam a usar, para o admin de teste, uma senha nova sorteada a cada rodada, e o repositório deixa de guardar senha fixa ou hash.

- Removido o hash bcrypt fixo do admin de teste em src/test/resources/e2e/dados.sql: a pessoa admin@e2e.local agora é criada sem senha.
- Script e2e/rodar.sh agora define a senha do admin de teste a cada rodada (derivada da senha sorteada), gravando o hash com pgcrypto, que é removido logo depois.
- Variável E2E_SENHA dos testes e2e agora recebe a senha sorteada no lugar do valor fixo.

### 10.0.1 — 15/12/2026

A API deixa de criar o administrador inicial na inicialização a partir de variáveis de ambiente; o primeiro admin agora é cadastrado direto no banco.

- Removida a criação automática do admin inicial (classe AdminInicial), que definia senha e papel ADMIN da pessoa indicada em AUTH_ADMIN_EMAIL na subida da API
- Variáveis de ambiente AUTH_ADMIN_EMAIL e AUTH_ADMIN_SENHA (propriedades auth.admin.email/senha) não são mais lidas. Sugestão: tirá-las do .env do servidor. Em instalação nova, o primeiro administrador precisa ser criado direto no banco (senha_hash e papel ADMIN na tabela pessoa)
- Removidos os métodos Pessoa.tornarAdmin e PessoaService.definirComoAdmin, junto com os testes deles; os testes passam a usar definirPapel(Papel.ADMIN)
- Testes e2e: o admin de teste nasce no dados.sql sem senha; o rodar.sh sorteia a senha a cada rodada e grava o hash só no banco temporário (nenhuma senha nem hash no git), e os testes leem E2E_EMAIL e E2E_SENHA
- Removido o bloco auth.admin do config/dev-secrets.example.yaml e incluído .env.bak-* no .gitignore

### 10.0.0 — 14/12/2026

As fotos do Crescimento deixam de usar links temporários assinados e passam a abrir só para quem está logado e é da família da criança, por um cookie das fotos ou pelo login no cabeçalho.

- Alterado o GET /v1/crescimento/fotos/{id}/arquivo: agora exige login (cookie das fotos ou cabeçalho Authorization) e ser da família da criança; os parâmetros exp e sig foram removidos e foto de outra família ou inexistente responde 404 sem corpo, quebrando a compatibilidade com links antigos
- Novo endpoint POST /v1/crescimento/fotos/sessao: grava o cookie casa_fotos (HttpOnly, SameSite=Strict, Secure em HTTPS, restrito ao caminho das fotos) válido até o login vencer, para as tags <img> abrirem as fotos
- Novo endpoint DELETE /v1/crescimento/fotos/sessao (sem login): apaga o cookie das fotos e envia Clear-Site-Data para limpar o cache do navegador ao sair do sistema
- Alteradas as URLs das fotos nas respostas: endereço fixo por tamanho (?v=MINI/MEDIA/ORIGINAL) e removido o campo expiramEm de FotoUrls; o front precisa abrir a sessão das fotos antes de exibi-las
- Imagens agora ficam no cache privado do navegador por um ano (Cache-Control immutable)
- Removidas as variáveis de ambiente CRESCIMENTO_LINK_SEGREDO e CRESCIMENTO_LINK_VALIDADE (crescimento.link-segredo e crescimento.link-validade), que deixam de ser usadas no servidor
- Testes de segurança atualizados para o cookie das fotos, o login pelo cabeçalho e o acesso por família

### 9.2.0 — 14/12/2026

Nova API de monitoramento dos ares-condicionados: o Home Assistant envia as leituras a cada minuto e a API mostra o estado atual, o esforço do compressor, o consumo e o histórico, com alertas e aviso no Telegram.

- Novo endpoint POST /v1/ar-condicionado para o Home Assistant gravar uma leitura por minuto de cada ar (modo, temperatura ajustada e ambiente, filtro e potência). Aceita X-API-KEY (INTEGRACAO) ou ADMIN e valida o entity_id climate.* e o modo.
- Novo endpoint GET /v1/ar-condicionado com a situação atual de cada ar: ligado/desligado e desde quando, esforço do compressor (BAIXO, MEDIO, MAXIMO), minutos ligado hoje, potência e kWh do dia. Só ADMIN.
- Esforço do compressor calculado pela potência medida sobre uma referência (percentil 95 dos últimos 30 dias, quando o ar tem 10 h com medição, ou a potência da etiqueta). Sem referência, o cálculo usa a diferença entre o ambiente e o ajustado.
- Novo endpoint PUT /v1/ar-condicionado/potencia-nominal para cadastrar ou apagar a potência da etiqueta de cada ar (de 100 a 20.000 W).
- Novos endpoints GET /v1/ar-condicionado/dia (ponto a ponto e períodos no máximo), /dias (resumo diário com kWh) e /horas (% do tempo ligado por hora), com padrão dos últimos 30 dias e limite de 366 dias por consulta.
- Alertas de compressor no máximo há 1 h ou mais, de ajuste abaixo de 24 °C no modo de resfriar e de falta de leitura do HA há mais de 3 min. O alerta de compressor no máximo é enviado pelo Telegram aos administradores (cron configurável em ar-condicionado.aviso-cron, padrão a cada 5 min).
- Novas tabelas amostra_ar_condicionado e ar_condicionado_aparelho no banco do monitoramento, criadas pela própria API. As leituras antigas são apagadas todo dia às 3h35, seguindo a retenção do monitoramento.
- Documentação do OpenAPI e regras de segurança atualizadas, com testes novos de unidade, de contrato, de segurança e e2e.

### 9.1.0 — 14/12/2026

A importação do relatório anual do inversor solar está de volta: agora dá para gravar a produção de cada mês de um ano, e esses meses passam a aparecer na geração anual.

- Novo endpoint POST /v1/geracao-solar/relatorio-anual (só ADMIN). Recebe em JSON o campo 'ano' e um campo por mês, de "1" a "12", com a produção em kWh copiada da linha 'Monthly Production(kWh)' do relatório anual do inversor. Devolve os meses gravados.
- Aceitos valores em texto ou número, nos formatos '1234.50' e '1.234,50'. Os valores são arredondados para duas casas. Meses ausentes, vazios ou zerados ficam de fora.
- Importar o mesmo ano de novo substitui os valores na tabela geracao_solar_mensal. Os meses que já existiam são atualizados junto com a data da importação.
- O endpoint responde 400 com mensagem nestes casos: ano ausente ou inválido, campo desconhecido, mês repetido, produção negativa ou que não é número, valor acima de 9.999.999,99 kWh, relatório sem nenhuma produção ou com produção em um mês que ainda não chegou.
- Descrição da tag Geração solar no OpenAPI atualizada, com exemplo do corpo da importação.
- Testes novos de contrato, segurança (só ADMIN), serviço e validação do relatório. O teste e2e agora importa o relatório pela API em vez de inserir o mês direto no banco.

### 9.0.0 — 10/12/2026

A geração solar não aceita mais a importação do relatório anual do inversor; os meses que já foram importados continuam aparecendo na consulta por ano.

- Removido o endpoint POST /v1/geracao-solar/relatorio-anual, que importava a produção mensal (kWh) do relatório anual do inversor. Quem ainda chama essa rota precisa ser ajustado.
- Mantida a leitura dos meses já gravados na tabela geracao_solar_mensal: GET /v1/geracao-solar/{ano} continua usando o maior valor entre o Home Assistant e o mês importado. Não há migração de banco.
- Descrição da tag "Geração solar" no Swagger atualizada para dizer que os meses importados antes ainda entram na consulta por mês.
- Removidos a validação do relatório anual (RelatorioAnual) e os métodos de gravação e atualização da entidade GeracaoSolarMensal.
- Testes de contrato, segurança e unidade da importação removidos. O teste e2e agora lê um mês já cadastrado em 2019, inserido em e2e/dados.sql.

### 8.0.0 — 10/12/2026

Simplifica a API: remove o endpoint antigo de histórico FIPE por código e unifica o tratamento de serviços indisponíveis e o preparo das tabelas do monitoramento, sem mudar o que as outras telas recebem.

- Removido o endpoint GET /v1/carros/{codigoFipe} (histórico FIPE por código), junto com o CarroResponse e a regra de acesso de /v1/carros. Os valores FIPE seguem disponíveis por /v1/veiculos. Quem ainda chamar a rota antiga deixa de receber os dados.
- Exceções FipeIndisponivelException, HomeAssistantIndisponivelException, MonitorIndisponivelException e PiholeIndisponivelException unificadas em ServicoIndisponivelException. A resposta continua sendo 503 com a mesma mensagem.
- Nova classe TabelasDoMonitor, que cria uma única vez as tabelas no MariaDB do monitoramento e transforma falhas do banco em 503. Agora é usada pelos serviços de Internet, Servidor e Ventilação.
- Preparo das tabelas do Servidor e da Ventilação passa a ser sincronizado, como já era na Internet, e o log de tabelas prontas informa o serviço.
- Registro das configurações do Google e do Telegram movido para os próprios componentes, com a remoção de AgendaConfig e de um package-info vazio do Crescimento.
- Testes ajustados à nova exceção, com o novo TabelasDoMonitorTest e sem os testes e dados e2e da rota /v1/carros.

### 7.7.9 — 10/12/2026

Refatoração interna de compras e cartões que protege os dados das entidades contra alterações indevidas, sem mudar o comportamento da API.

- Removidos os setters públicos das entidades Categorias, CompraParcela e TipoLancamento; construtores restritos (privado para o builder, protegido para o JPA)
- Cartões (TipoLancamento) agora são criados e alterados pelos métodos de domínio novo(...) e alterar(...), usados pelo CartaoService
- Lista de parcelas da compra passa a ser somente leitura fora da própria Compra; as parcelas só mudam pelos métodos da compra
- Relação Compra → parcelas marcada com exclusão em cascata (@OnDelete CASCADE) no mapeamento Hibernate
- Constante TODAS_AS_PARCELAS e atalho CompraResponse.de(lista) para a busca por período sem filtro de última parcela
- Novo teste garantindo que as parcelas não podem ser alteradas por fora da compra

### 7.7.8 — 10/12/2026

Esta versão reforça as validações e a privacidade de compras, cartões, filtros e pessoas, além de travar o valor das compras canceladas.

- Valor de compra cancelada (marcação [CANCELADA x/y DE valor]) travado: só aceita edição sem mudar o valor, reversão para o valor e as parcelas originais ou novo cancelamento calculado pelo valor original.
- Validação de compras mais rígida: recusa valor zero, mais de 2 casas decimais, valor acima de 9.999.999.999.999,99 e parcelas ou partes da divisão entre pessoas que ficariam com R$ 0,00.
- Edição de compra recusada quando vem com mais de uma pessoa. Edição e remoção passam a travar a compra no banco (lock pessimista) para evitar alterações simultâneas.
- PUT da situação da fatura do cartão exige o campo `paga`: sem ele, a requisição é recusada e o pagamento registrado não é apagado.
- GET /v1/filtros/anos e /v1/filtros/meses: o usuário comum vê só os anos e meses com parcelas dele, e o administrador continua vendo todos.
- GET /v1/compras com o parâmetro `pessoa` passa a conferir o acesso e responde 403 quando a pessoa é outra.
- GET de pessoas: o usuário comum recebe só id e nome das outras pessoas. E-mail, papel, ativo e temAcesso vêm apenas para ADMIN e para a própria pessoa.
- Listagem de registros de compras ordenada por data da compra (da mais recente para a mais antiga), conversão para maiúsculas independente do idioma do servidor e novos testes de contrato e de regras.

### 7.7.7 — 07/12/2026

Versão de correções da revisão: limite de parcelas, nome de cartão único, edição de contas que mantém o que foi informado à mão e menos consultas ao banco na agenda, nas despesas e nos cartões.

- Limite de parcelas: compras aceitam no máximo 120 e contas parceladas no máximo 600. Acima disso a API responde 400. Migração V32__limite_de_parcelas.sql cria as restrições ck_compra_numero_parcelas_maximo e ck_conta_total_parcelas_maximo
- Nome de cartão único, sem diferença entre maiúsculas e minúsculas nem espaços nas pontas: migração V33__cartao_nome_unico.sql (roda fora de transação) cria o índice uq_tipo_lancamento_nome e falha se já houver cartões com o mesmo nome, que precisam ser renomeados ou juntados antes. Nome repetido agora dá 409 com a mensagem "Já existe um cartão com esse nome"
- Corrigida a edição de conta (PUT /v1/contas/{id}): os lançamentos marcados à mão como pagos ou não pagos e, nas contas de valor variável, os que já têm o valor real informado deixam de ser recalculados
- Corrigido o filtro de compras por cartão, que agora compara o nome exato em vez de usar LIKE. Os valores das parcelas de compra (valorParcela, valorFaltante, valorTotal) passam a ser calculados com BigDecimal, sem arredondamento de double
- Menos consultas ao banco: faturas da agenda, despesas anuais (GET /v1/despesas/{ano}, que agora exige ano com 4 dígitos), lista de cartões com a quantidade de compras e valores reais das contas variáveis são lidos numa consulta só. Associações de Conta e Compra passaram a ser carregadas sob demanda (LAZY)
- Datas de criação e atualização da Agenda e do Crescimento (criança, diário, exame, família, foto, marco, medida, vacina) passam a vir do relógio da aplicação. No envio de fotos e exames, o processamento do arquivo fica fora da transação do banco
- Alertas da agenda e coleta do monitoramento do servidor não rodam mais duas vezes ao mesmo tempo: se a rodada anterior ainda não terminou, a nova é pulada. Corrigido também o preparo das tabelas e a leitura do último IP no monitoramento de internet
- Script config/flyway/migrar.sh ganhou a ação repair, que tira do histórico as migrações que falharam, e passou a usar -postgresql.transactional.lock=false. Com isso a V33 pode rodar sem transação

### 7.7.6 — 07/12/2026

Contas parceladas encerradas antes do fim passam a mostrar só as parcelas restantes que ainda serão cobradas, e o valor restante acompanha essa contagem.

- Corrigido o cálculo de parcelas restantes e do valor restante de contas parceladas encerradas antes do fim: as parcelas depois do encerramento deixam de ser contadas.
- Contagem de parcelas restantes agora usa a última parcela cobrada, inclusive antes do início da conta e em contas com parcelas antecipadas.
- Novos testes em ContaTest para conta encerrada, com e sem antecipação.

### 7.7.5 — 07/12/2026

Corrige a edição de contas parceladas já encerradas e o texto da idade da criança no Crescimento, além de ampliar os testes automatizados.

- Corrigida a edição de conta parcelada encerrada antes do fim: o encerramento é mantido mesmo ao aumentar as parcelas, e o primeiro mês não pode ficar depois do mês de encerramento (mensagem "Esta conta foi encerrada em MM/AAAA…")
- Corrigido o texto da idade no Crescimento (ex.: "1 ano, 2 meses e 3 dias"): agora segue a mesma contagem de meses completos usada no resto do sistema, inclusive no fim do mês e para quem nasceu em 29 de fevereiro
- Data de atualização de criança, registros do diário, marcos, medições e vacinas passa a vir do relógio da aplicação, como as demais datas
- Novos testes de lançamentos de contas (pagamento, débito automático e valor real) e de contas parceladas encerradas
- Novos testes do Crescimento: idade e prematuridade, validação dos registros do diário e linha do tempo, álbum de mesversários, fotos do registro, marcos e vacinas
- Novos testes dos valores FIPE do Carro e das métricas da Saúde do Servidor (CPU, rede, discos, memória e período de consulta)

### 7.7.4 — 07/12/2026

Os centavos das compras parceladas e das compras divididas entre pessoas agora fecham com o valor total, e foram adicionados testes de regras e de acesso.

- Corrigida a divisão das parcelas: os centavos que sobram ficam na primeira parcela, e a soma das parcelas passa a fechar o valor da compra
- Corrigida a divisão de uma compra entre várias pessoas: o valor de cada uma é arredondado para baixo, a sobra fica com a primeira pessoa e a soma bate com o total (antes o arredondamento podia passar do total)
- Corrigido o valor restante da parcela, que agora é calculado pelo valor das parcelas seguintes, sem a sobra de centavos da primeira
- Validação da compra: o número de parcelas passa a ser obrigatório, e um nome de pessoa vazio ou só com vírgulas é recusado com mensagem clara
- Novos testes de acesso: um usuário comum recebe 403 ao usar o pessoaId de outra pessoa em /v1/contas, /v1/contas/lancamentos, /v1/faturas, /v1/rendas e /v1/orcamentos-cartao, e o admin tem acesso
- Novos testes das regras de cartões (limites do nome e do dia de vencimento, exclusão, pagamento de fatura, estorno e virada do ano), de compras, de faturas e do acesso à família no Crescimento

### 7.7.3 — 07/12/2026

Testes automatizados novos para o cadastro de crianças e as medições do Crescimento, sem mudança no funcionamento do sistema.

- Novos testes de unidade do CriancaService: cadastro com nome limpo, exigência de nome, nascimento e sexo, faixas das medidas ao nascer e foto de perfil só depois do cadastro
- Testes das permissões no CriancaService: escrita exigida para criar, atualizar e excluir, e só leitura exigida para consultar
- Teste da ordem de exclusão da criança: foto de perfil retirada antes de apagar fotos, exames e o cadastro
- Novos testes de unidade do MedicaoService: data entre o nascimento e hoje, pelo menos uma medida, unidades (kg/cm) e limites das faixas
- Testes da observação da medição: espaços removidos, texto vazio vira nulo e limite de 1000 caracteres
- Testes que impedem atualizar ou excluir medição de outra criança, inclusive quando a medição vem do registro do diário

### 7.7.2 — 07/12/2026

A imagem Docker passa a criar a pasta de log da API com permissão para o usuário sem privilégios que roda a aplicação.

- Pasta /var/log/casa-api criada na imagem Docker, com dono e grupo casa (uid 10001), para que a API consiga gravar os logs sem rodar como root

### 7.7.1 — 06/12/2026

Versão do driver JDBC do MariaDB, usado no monitoramento, fixada em 3.5.11.

- Propriedade mariadb.version (3.5.11) adicionada ao pom.xml. Ela substitui a versão do mariadb-java-client definida pelo Spring Boot.

### 7.7.0 — 06/12/2026

Esta versão reforça a segurança do login, das compras e do contêiner, e passa a registrar quem cadastrou cada compra e a qual divisão ela pertence.

- Login em POST /auth/login com bloqueio também por origem: 20 senhas erradas vindas do mesmo endereço bloqueiam esse endereço por 15 minutos, e o bloqueio fica registrado no log.
- Login reforçado: e-mail com mais de 254 caracteres ou senha com mais de 128 são recusados, a senha é conferida mesmo quando o e-mail não existe (o tempo de resposta fica igual nos dois casos) e tentativas antigas deixam de ser guardadas.
- Endereço real do cliente lido pelos cabeçalhos do proxy (server.forward-headers-strategy e Tomcat remoteip, aceitando só proxies da rede 172.16.0.0/12).
- Compras: quem não é admin só cadastra compras das quais faz parte, e uma mesma pessoa não pode aparecer duas vezes na divisão.
- Compras divididas: quem cadastrou pode editar e apagar todas as partes (apagar uma remove a divisão inteira). Quem recebeu uma parte apaga só a sua.
- Novo campo cadastradaPor no registro de compras. Migração V31 adiciona as colunas cadastrada_por_id e divisao_id e os índices na tabela compra (sem perda de dados, é aplicada na subida da API).
- Swagger e /v3/api-docs desligados por padrão: para ligar, defina SWAGGER_ENABLED=true.
- Contêiner da API passa a rodar com o usuário sem privilégios casa (UID 10001), e não mais como root.

### 7.6.1 — 06/12/2026

Corrigida uma falha nas Contas: quando várias telas pediam os lançamentos da mesma conta ao mesmo tempo, a geração dos meses que faltavam podia dar erro ou duplicar registros.

- Corrigida a geração dos lançamentos que faltam em GET /v1/contas/lancamentos: a inserção agora usa "on conflict (conta_id, competencia) do nothing" (restrição uq_lancamento_mes, que já existe), então leituras ao mesmo tempo não dão erro nem criam o mesmo mês duas vezes
- Os lançamentos que faltam passam a ser inseridos na ordem da conta e do mês e depois relidos do banco; se nada falta, a consulta é feita uma vez só
- Nova consulta ContaLancamentoRepository.inserirSeNaoExistir no lugar do saveAll
- Novos testes de unidade da ordem de inserção e da leitura sem nova gravação, e teste e2e com 8 leituras simultâneas de uma conta nova conferindo 12 lançamentos sem duplicatas
- Sem migração de banco nem configuração nova

### 7.6.0 — 06/12/2026

Os compromissos da agenda agora podem se repetir toda semana, mês ou ano, e cada usuário pode guardar a tarifa de energia (R$ por kWh) para calcular a economia da energia solar.

- Novos campos `repeticao` (NAO, SEMANAL, MENSAL ou ANUAL; padrão NAO) e `repetirAte` (vazio = sem fim) no cadastro de compromisso da Agenda.
- Compromisso que se repete aparece na agenda em cada data do período consultado. Cada ocorrência tem chave própria (`compromisso:<id>:<data>`) e traz `repeticao`, `repeteDesde` e `repetirAte`. A repetição mensal no dia 31 cai no último dia dos meses mais curtos.
- Novas validações: um período de vários dias não pode se repetir, a repetição não pode terminar antes da primeira data e um compromisso que se repete não pode ser marcado como feito.
- Novo endpoint GET /v1/geracao-solar/tarifa para ver a tarifa de energia do usuário (só ADMIN).
- Novo endpoint PUT /v1/geracao-solar/tarifa para gravar a tarifa (só ADMIN). Vazio ou zero apaga. O valor é arredondado para 4 casas e precisa ser maior que 0 e menor que 100.
- Migration V29__compromisso_repeticao: colunas `repeticao` e `repetir_ate` e checks na tabela `compromisso`. Precisa ser aplicada no servidor.
- Migration V30__pessoa_tarifa_energia: coluna `tarifa_energia numeric(6,4)` com check de valor positivo na tabela `pessoa`. Precisa ser aplicada no servidor.
- Testes novos da repetição, da tarifa e do acesso só de ADMIN. Estrutura do banco dos testes e2e atualizada.

### 7.5.0 — 05/12/2026

Nova integração com o Pi-hole do servidor: o administrador pode ver estatísticas, consultas e aparelhos e controlar bloqueio, domínios e listas pela API.

- Novos endpoints de leitura em /v1/servidor/pihole, só para ADMIN: GET /resumo (bloqueio, consultas das últimas 24 h, servidores DNS e gráfico em blocos de 10 minutos), GET /ranking, GET /aparelhos e GET /sistema (versões, uso da máquina, mensagens e banco de consultas)
- Endpoint GET /v1/servidor/pihole/consultas com o registro de consultas paginado por cursor e filtros por domínio (aceita coringa *), cliente, tipo e situação
- Endpoint PUT /v1/servidor/pihole/bloqueio para ligar ou desligar o bloqueio, com pausa opcional de até um dia que volta sozinha
- Endpoints para permitir ou bloquear domínios (exatos ou regex) e para gerenciar listas de bloqueio e de permissão: GET/POST /dominios e /listas, PUT e DELETE /dominios/{id} e /listas/{id}
- Ações POST /v1/servidor/pihole/listas/atualizar (gravity, devolve as últimas linhas da saída), POST /dns/reiniciar e DELETE /mensagens/{id}
- Novas variáveis de ambiente PIHOLE_URL e PIHOLE_SENHA, que precisam ser definidas no servidor; sem elas, os endpoints do Pi-hole respondem 503 e o restante da API segue funcionando
- Erros do Pi-hole convertidos em respostas claras: 503 quando está fora do ar ou recusa a senha (com pausa de 1 minuto antes de tentar de novo), 409 quando recusa a ação e 404 quando o item não existe
- Novos testes do serviço do Pi-hole, dos contratos dos endpoints e do acesso restrito a ADMIN

### 7.4.0 — 03/12/2026

A agenda agora aceita compromissos de vários dias, como férias, que aparecem em qualquer consulta que pegue algum desses dias e vão para o Google Agenda como um evento de dia inteiro.

- Novo campo opcional `dataFim` no compromisso (POST/PUT /v1/agenda/compromissos) para marcar um período; vazio ou igual a `data` continua sendo um dia só
- Campo `dataFim` no item da agenda (GET /v1/agenda). Um período que começou antes do intervalo consultado também aparece, se algum dos dias cair dentro dele
- Validações do período: o último dia não pode vir antes do primeiro, o período tem no máximo 366 dias, um período não tem hora (ela é descartada) e não aceita os alertas NA_HORA nem UMA_HORA_ANTES
- Sincronização com o Google Agenda: o período vai como evento de dia inteiro, do primeiro ao último dia
- Migration V28__compromisso_periodo.sql: cria a coluna `compromisso.data_fim` e a restrição `compromisso_data_fim_depois_do_inicio` (data_fim > data). Precisa ser aplicada com `docker compose run --rm migrar` antes do deploy da API, porque a nova versão já lê essa coluna
- Novos testes de unidade e e2e para períodos de vários dias, e a estrutura do banco de testes e2e foi atualizada

### 7.3.0 — 03/12/2026

As faturas do cartão agora podem ser marcadas como pagas ou não pagas, e a lista de faturas mostra essa situação e a data do pagamento.

- Novo endpoint PUT /v1/cartoes/{id}/faturas/{ano}/{mes} para marcar a fatura do cartão num mês como paga ou não paga (corpo com `paga` e `dataPagamento`; sem data, vale a data de hoje).
- Novos campos `paga` e `dataPagamento` em cada fatura de GET /v1/cartoes/{id}/faturas.
- Nova tabela `cartao_fatura_paga` (cartão + mês da fatura + data do pagamento), apagada junto com o cartão.
- Migration V27__fatura_do_cartao_paga.sql: cria a tabela com GRANT para o `casa_app` e já marca como pagas todas as faturas de meses anteriores ao atual, com o dia de vencimento do cartão como data do pagamento. Aplicar com `docker compose run --rm migrar` antes do deploy da API.
- Testes de unidade, de permissão e e2e para marcar e desmarcar fatura paga.

### 7.2.0 — 03/12/2026

Cada cartão agora tem uma consulta de faturas que mostra as parcelas de todas as pessoas agrupadas pelo mês de vencimento, com o total de cada mês. Também vem um script opcional para juntar os cartões C6 num só.

- Novo endpoint GET /v1/cartoes/{id}/faturas: devolve as faturas do cartão, uma por mês de vencimento, da mais recente para a mais antiga, com ano, mês, total e lista de parcelas. Cartão que não existe dá erro de recurso não encontrado.
- Cada parcela da fatura vem com produto, pessoa, data da compra, vencimento, número da parcela, total de parcelas e valor (novo record ParcelaDaFatura).
- Nova consulta parcelasDoCartao no CompraParcelaRepository, que traz as parcelas de todas as compras do cartão.
- O acesso às faturas segue as mesmas permissões das outras rotas de cartões.
- Novo script manual banco/migrar-cartoes-c6.sql: junta no cartão "C6" todos os cartões com "c6" no nome, passa as compras para ele e apaga os cartões antigos. Ele não roda sozinho e apaga dados, então cabe ao usuário decidir se e quando rodar no servidor (psql -v ON_ERROR_STOP=1 -f). Para só conferir o resultado, troque COMMIT por ROLLBACK.
- Testes de unidade, de segurança e e2e para as faturas do cartão.

### 7.1.0 — 03/12/2026

A agenda de cada usuário agora se liga ao Google Agenda: traz os eventos e feriados do Google e envia os itens da casa para uma agenda "Casa" na conta Google.

- Novos endpoints em /v1/agenda/google: GET (estado da conexão), POST /conexao e POST /conexao/concluir (autorização OAuth com PKCE colando o endereço 127.0.0.1), POST /sincronizacao (sincroniza agora) e DELETE (desconecta, apaga a agenda "Casa" e revoga o acesso)
- Sincronização automática a cada 10 minutos (AGENDA_GOOGLE_CRON), cobrindo 31 dias para trás e 366 para frente, com os eventos dos calendários visíveis aparecendo na agenda como tipo GOOGLE
- Feriados nacionais do Google mostrados na agenda como tipo FERIADO, sem alerta no Telegram
- Compromissos, contas, faturas, consultas, vacinas e mesversários enviados para uma agenda "Casa" criada no Google, com cores por tipo e atualização só quando o item muda
- Alerta no Telegram (📆) também para os eventos trazidos do Google
- Acesso permanente ao Google guardado cifrado com AES-GCM; novas variáveis opcionais GOOGLE_CLIENT_ID, GOOGLE_CLIENT_SECRET, GOOGLE_CHAVE_TOKENS (base64 de 32 bytes) e GOOGLE_REDIRECT_URI. Sem elas a integração fica desligada
- Migração V26__agenda_google cria as tabelas google_conta, google_evento e google_item_enviado e dá permissão ao casa_app; precisa ser aplicada no servidor
- Testes novos da cifragem, da conexão, da conversão e da sincronização com o Google, além de ajustes nos testes de alertas, fontes, contrato dos endpoints e e2e

### 7.0.0 — 03/12/2026

Cadastro de cartões com o dia de vencimento de cada fatura, uma fatura por cartão na agenda e categoria obrigatória nas compras.

- Novos endpoints /v1/cartoes (GET, POST, PUT /{id}, DELETE /{id}), só para administrador: cadastro dos cartões com nome único e dia de vencimento da fatura (1 a 31, opcional), mostrando quantas compras usam cada cartão; cartão com compras não pode ser excluído
- Agenda mostra uma fatura por cartão ("Fatura <cartão>"), no dia de vencimento do cadastro do cartão e com o total das parcelas daquele cartão no mês; cartões sem dia de vencimento ficam fora da agenda
- Alerta do Telegram da fatura passa a trazer o nome do cartão
- Removido o campo diaVencimentoFatura de GET/PUT /v1/agenda/configuracao, que agora guarda só o chat do Telegram (mudança incompatível)
- Categoria passa a ser obrigatória ao salvar compras em /v1/compras (categoriaId); sem ela a API responde 400 (mudança incompatível)
- Migração V24__agenda.sql alterada: o dia de vencimento sai de pessoa (dia_vencimento_fatura) e vai para tipo_lancamento.dia_vencimento, com a verificação de 1 a 31
- Nova migração V25__compra_categoria_obrigatoria.sql: cria a categoria "Outros" se não existir, coloca nela as compras sem categoria e torna compra.categoria_id obrigatória; precisa ser aplicada no servidor antes do deploy
- Testes de unidade, de segurança e e2e para os cartões, as faturas por cartão e a categoria obrigatória

### 6.3.0 — 02/12/2026

Nova Agenda por usuário, que junta os compromissos marcados, os vencimentos das contas, a fatura do cartão e os compromissos das crianças do Crescimento, com alertas pelo Telegram.

- Novo endpoint GET /v1/agenda?de=&ate= (até 400 dias) que reúne compromissos marcados, vencimentos das contas, fatura do cartão e consultas de retorno, vacinas pendentes e mêsversários das crianças das famílias do usuário
- Novos endpoints de compromissos em /v1/agenda/compromissos: criar, buscar, alterar, excluir e marcar ou desfazer como feito (POST/DELETE /{id}/concluido)
- Alertas no Telegram para cada compromisso (nenhum, na hora, 1 h antes, no dia às 8h ou na véspera às 19h), além de avisos na véspera e no dia para contas, fatura e consultas e no dia para vacinas e mêsversários; um alerta já enviado não é repetido
- Novos endpoints GET/PUT /v1/agenda/configuracao (id do chat do Telegram e dia de vencimento da fatura) e POST /v1/agenda/configuracao/teste-telegram para mandar uma mensagem de teste
- Migração V24__agenda.sql: colunas telegram_chat_id e dia_vencimento_fatura em pessoa e tabelas compromisso e agenda_alerta_enviado, com permissão para casa_app; precisa ser aplicada no servidor
- Novas variáveis de ambiente TELEGRAM_TOKEN (token do bot; sem ele os alertas ficam desligados) e AGENDA_ALERTAS_CRON (padrão a cada 5 minutos)
- Limpeza diária, às 3h40, dos registros de alertas enviados há mais de 60 dias
- Novos testes unitários da agenda e dos alertas, e ampliados os testes de contrato e e2e

### 6.2.0 — 02/12/2026

No Crescimento, agora dá para marcar uma consulta de retorno como realizada, e ela sai da agenda e do aviso de próxima consulta.

- Novo endpoint POST /v1/crescimento/criancas/{criancaId}/retornos/{data}/realizado (só responsáveis): marca como realizados os retornos pendentes da data e responde 404 quando não há nenhum.
- Retornos marcados como realizados saem do cálculo da proximaConsulta no resumo da criança e da agenda.
- Mudar a data do retorno no registro desfaz a marca. Mudar outros campos mantém a marca.
- Nova coluna crescimento.registro.retorno_realizado (boolean, padrão false): a migração db/crescimento/V9__retorno_realizado.sql deve ser aplicada à mão no servidor antes do deploy.
- Novos testes do endpoint e da regra de retorno realizado. Estrutura do banco dos testes e2e atualizada.

### 6.1.0 — 02/12/2026

O monitor do host passa a mostrar quais imagens dos containers em uso estão desatualizadas em relação ao registro, e deixa de contar como pendentes os pacotes apt adiados por fase.

- Novo campo imagensDesatualizadas no bloco de atualizações do host.json, no lugar de imagensNovas7d: a lista agora vem da comparação do digest local de cada imagem em uso com o do registro (via docker buildx imagetools), e não mais dos logs do Diun
- Novos campos imagensVerificadasEm (última verificação bem-sucedida) e imagensErro (mensagem quando o registro não responde) no host.json
- Imagens construídas localmente (casa, casa-api, robôs) e as que nenhum container está usando ficam de fora da verificação; o limite é de 10 s por imagem e a verificação para no primeiro erro, com cache de 6 h
- Pacotes apt adiados por fase (phased updates) deixam de aparecer como pendentes, já que o apt upgrade ainda não os instala
- Cache do script de coleta passa a guardar também resultados vazios e, quando o comando falha ou passa do tempo limite, mantém o resultado anterior e só tenta de novo depois de 1 h, para não consumir o limite de pulls do Docker Hub
- O host precisa ter o plugin docker buildx instalado para a verificação das imagens funcionar

### 6.0.1 — 02/12/2026

Os nomes dos containers na lista de processos do Servidor passam a vir do arquivo que o timer casa-monitor-host grava, e a API deixa de usar o docker-proxy.

- Nomes dos containers na lista de processos agora vêm da lista docker.containers do arquivo do host (casa-monitor-host), associados pelo ID completo do container
- Script config/host/casa-monitor-host.sh passa a gravar o ID de cada container no docker inspect; é preciso atualizar o script no servidor para os nomes aparecerem
- Removidos o LeitorContainers e a chamada HTTP ao Docker: a API não acessa mais o Docker
- Removida a configuração monitor.docker-url (variável de ambiente MONITOR_DOCKER_URL), que agora é ignorada e pode sair do ambiente
- Removido o template config/docker-proxy/haproxy.cfg.template; o container docker-proxy deixa de ser necessário
- Testes ajustados: novo teste de LeitorHost.nomesDosContainers e removido o LeitorContainersTest

### 6.0.0 — 02/12/2026

O monitoramento do servidor deixa de coletar e guardar o uso de cada container Docker (a aba Containers foi removida), e o Docker passa a ser consultado só para mostrar o nome dos containers na lista de processos.

- Removido o campo containers da resposta de GET /v1/servidor/agora (contrato incompatível para quem ainda lê esse campo)
- Removidos os campos containers e serieContainers da resposta de GET /v1/servidor/dia
- Parada a coleta por minuto do CPU, memória, rede e disco de cada container, e também a limpeza diária dessas amostras
- Tabela amostra_container apagada (DROP TABLE IF EXISTS) automaticamente ao subir a aplicação; o histórico dos containers no MariaDB do monitoramento é perdido
- Removida a configuração monitor.retencao-containers-dias (variável MONITOR_RETENCAO_CONTAINERS_DIAS), que pode ser tirada do ambiente do servidor
- docker-proxy (haproxy.cfg.template) passa a liberar só GET /containers/json; a rota /containers/{id}/stats agora é bloqueada
- LeitorContainers simplificado: devolve só o nome de cada container pelo ID para a lista de processos do host
- Testes ajustados ao novo contrato e ao novo leitor de nomes dos containers

### 5.5.0 — 02/12/2026

O monitoramento do servidor ganha uma visão dos processos do host no estilo do htop, com CPU por núcleo, memória, swap, carga e a lista completa de processos.

- Novo endpoint GET /v1/servidor/processos, só para admin: CPU total e por núcleo, memória usada e em cache, swap, carga de 1/5/15 min, tempo ligado e contagem de tarefas, threads e processos rodando
- Para cada processo: PID, PPID, usuário, nome, linha de comando, container Docker, estado, % de CPU e de memória, memória residente e virtual, prioridade, nice, threads e tempo de CPU acumulado; a lista vem ordenada por uso de CPU
- Senhas e tokens na linha de comando saem mascarados (senha=, --password, Bearer, usuário:senha@ em URL, mysql -p)
- Leitura feita a partir do /proc do host; respostas pedidas com menos de 1 s de intervalo são reaproveitadas e os nomes dos containers ficam em cache por 30 s
- Novas variáveis de ambiente opcionais MONITOR_PROCESSOS_PROC_PATH (caminho do /proc do host montado no container) e MONITOR_PROCESSOS_PASSWD_ARQUIVO (arquivo passwd para mostrar o nome dos usuários). Sem MONITOR_PROCESSOS_PROC_PATH, o endpoint responde 503
- Para ligar no servidor, monte o /proc e o /etc/passwd do host no container e configure as duas variáveis
- Novos testes da leitura do /proc, da máscara de segredos, do cálculo de CPU e da proteção da rota (só admin)

### 5.4.0 — 02/12/2026

Esta versão traz renda e orçamento do cartão no cadastro da pessoa, o orçamento mensal do cartão com herança entre meses e o registro em log dos erros que derrubam telas do front, e deixa geração solar, veículos e carros restritos a ADMIN.

- Novos campos `renda` e `orcamentoCartao` no cadastro de pessoas (POST/PUT /v1/pessoas). Zero remove o valor. Na listagem, esses valores só aparecem para ADMIN e para a própria pessoa.
- Novo endpoint GET/PUT /v1/orcamentos-cartao/{ano}/{mes}?pessoaId=… para o teto de gastos mensal no cartão. O valor vale até outro mês ter valor próprio. Sem valor no mês, usa o do cadastro e informa isso nos campos `herdado` e `doCadastro`.
- Renda do mês (/v1/rendas) usa a renda do cadastro quando o mês não tem valor próprio. Novo campo `doCadastro` na resposta. Valor zero ou vazio deixa de apagar o mês e passa a salvar zero, o que corta a herança do mês anterior e volta para a renda do cadastro.
- Novo endpoint POST /v1/erros-tela, aberto a qualquer pessoa logada, que registra no log os erros que derrubam uma tela do front. Grava mensagem, pilhas, tela, versão, navegador e a pessoa, com os textos cortados e as quebras de linha limpas. Nada vai para o banco.
- Em produção, esses erros vão para o arquivo rotativo /var/log/casa-api/erros-tela.log (5 arquivos de 5 MB). O caminho pode ser trocado pela variável de ambiente opcional `ERROS_TELA_ARQUIVO`. A pasta precisa existir no servidor e a API precisa poder gravar nela.
- Acesso restrito a ADMIN em todo /v1/geracao-solar, /v1/veiculos (inclusive a listagem, antes aberta a qualquer usuário) e /v1/carros. Quem usa o papel USUARIO passa a receber 403 nessas rotas.
- Migrações V22__pessoa_renda e V23__orcamento_cartao a aplicar no servidor: novas colunas `renda` e `orcamento_cartao` em `pessoa`, ambas com CHECK de valor positivo, e nova tabela `orcamento_cartao_mensal` com GRANT para `casa_app`.
- Testes novos e atualizados para orçamento do cartão, renda, cadastro de pessoas, erros da tela e permissões.

### 5.3.2 — 01/12/2026

Simplifica as chaves compostas de renda mensal e fatura paga usando records do Java, sem mudar o comportamento da API.

- Chaves compostas RendaMensal.Id e FaturaPaga.Id convertidas de classes Lombok para records embutíveis (colunas pessoa_id e competencia mantidas, sem migração de banco)
- RendaResponse ajustado para ler a competência de origem pelo acessor do record
- Novo teste e2e que grava, atualiza e apaga renda (PUT/GET /v1/rendas/{ano}/{mes}) e fatura paga (PUT /v1/faturas/{ano}/{mes}) pela chave de pessoa e mês, incluindo a renda herdada de mês anterior

### 5.3.1 — 01/12/2026

Refatoração interna do código para usar recursos do Java 25, sem mudar o comportamento da API.

- Variáveis sem nome (`_`) adotadas nos `catch` cujas exceções são ignoradas e nos parâmetros de índice não usados dos RowMappers (Servidor, Internet, Ventilação, Passagens, Crescimento, segurança JWT)
- Métodos `getFirst()`/`getLast()` das coleções sequenciadas no lugar de `get(0)` e `get(size() - 1)` (Crescimento, Ventilação, Internet, Passagens, Servidor)
- Consultas JPQL/SQL de Compras (`CompraRepository`, `CompraParcelaRepository`) e dos filtros (`FiltroRepository`) reescritas como text blocks, sem mudar a lógica
- Removidos comentários obsoletos do pom.xml

### 5.3.0 — 01/12/2026

A geração solar passa a aceitar a importação do relatório anual do inversor, completando os meses que faltam no histórico do Home Assistant.

- Novo endpoint POST /v1/geracao-solar/relatorio-anual (só ADMIN) para importar em JSON a produção mensal em kWh do relatório anual do inversor: o campo 'ano' e um campo por mês, de "1" a "12"
- Aceitos valores em texto ou número, nos formatos '1234.50' e '1.234,50'. Meses ausentes, vazios ou zerados ficam de fora e importar o mesmo ano de novo substitui os valores
- Recusados com 400: ano inválido, campo desconhecido, produção negativa, acima do limite ou não numérica, e produção em mês que ainda não chegou
- GET /v1/geracao-solar/{ano} passa a juntar os meses importados ao histórico do Home Assistant, usando o maior valor de cada mês
- Nova tabela public.geracao_solar_mensal (migration V21__geracao_solar_mensal.sql, com GRANT para casa_app), que precisa ser aplicada no banco do servidor
- Testes de unidade, de contrato, de segurança e e2e para a importação do relatório anual

### 5.2.0 — 01/12/2026

Esta versão traz o monitor de preços de produtos, a antecipação de parcelas e o extrato de financiamentos nas contas, e muda as migrações de banco para o Flyway.

- Novos endpoints de preços, só para ADMIN: GET /v1/precos traz os produtos, o histórico do gráfico (por busca ou por dia) e os alertas enviados; POST /v1/precos/produtos cadastra, PUT /v1/precos/produtos/{id} edita ou pausa e DELETE /v1/precos/produtos/{id} exclui os produtos que o robô monitora.
- Nova migração db/precos/V1__estrutura.sql: cria o schema precos (tabelas produto, preco, alerta, estado e robo) e o papel robo_precos, que só recebe as permissões de que precisa. Precisa ser aplicada no servidor.
- Novo endpoint POST /v1/contas/{id}/antecipacao para antecipar as últimas parcelas de uma conta parcelada. Se vier o valorPago, o pagamento fica registrado como gasto pago. DELETE /v1/contas/{id}/antecipacao desfaz a antecipação.
- Novo endpoint GET /v1/contas/{id}/extrato com o extrato do financiamento: todas as parcelas com a situação de cada uma (paga, atrasada, a vencer, antecipada, encerrada) e os totais.
- Novos campos parcelasAntecipadas e parcelasAntecipaveis na resposta das contas e novo campo ultimaParcela nos lançamentos.
- Nova migração V20__parcelas_antecipadas.sql: cria a coluna parcelas_antecipadas na tabela conta. Precisa ser aplicada no servidor.
- Migrações agora rodam pelo Flyway com o script config/flyway/migrar.sh, com uma tabela de controle por pasta (migration, crescimento, passagens, precos). As migrações V6 a V19 deixaram de ter BEGIN/COMMIT. No servidor, rode 'migrar baseline' uma única vez antes do primeiro 'migrar migrate'.
- Corrigida a geração solar do dia lida do Home Assistant, que contava a sobra do total da véspera.

### 5.1.0 — 30/11/2026

Agora dá para cadastrar carros e acompanhar o valor deles na tabela FIPE mês a mês, com ficha técnica e histórico de preços registrado automaticamente todo dia.

- Novos endpoints de carros monitorados em /v1/veiculos: GET para listar (qualquer usuário), POST, PUT /{id} e DELETE /{id} para cadastrar, alterar e excluir (só ADMIN). O código FIPE e o ano-modelo são conferidos na tabela FIPE e o valor do mês já fica registrado.
- Novos endpoints de consulta à tabela FIPE (só ADMIN): /v1/veiculos/fipe/marcas, …/marcas/{marca}/modelos, …/modelos/{modelo}/anos e …/anos/{ano}, além de /v1/veiculos/fipe/codigos/{codigo}/anos e …/anos/{ano}.
- Ficha técnica opcional preenchida à mão: placa, cor, motor, potência, câmbio, consumo na cidade e na estrada, quilometragem e observações.
- Coleta automática do valor FIPE de cada carro todo dia às 7h10 (America/Sao_Paulo), sem repetir o mesmo mês. O histórico continua guardado quando o carro é excluído.
- Novas configurações com valor padrão: FIPE_URL (padrão parallelum.com.br/fipe/api/v2), FIPE_TOKEN (opcional, enviado no cabeçalho X-Subscription-Token) e FIPE_COLETA_CRON.
- Tabela FIPE fora do ar ou com limite de consultas atingido agora responde 503 com mensagem clara. Código FIPE ou ano-modelo inexistente responde 404.
- Migração V19__veiculo_monitorado precisa ser aplicada no servidor. Ela cria a tabela monitoramento.veiculo, adiciona a coluna ano_modelo e um índice único (código, ano-modelo, mês) em monitoramento.carro, troca a chave primária de carro para uq_carro_id e concede permissões ao casa_app.
- Novos testes de unidade, de contrato, de segurança e e2e para veículos e para a integração com a FIPE.

### 5.0.0 — 30/11/2026

A geração solar passa a ser lida direto do histórico do Home Assistant, e a API não grava mais leituras do inversor nem guarda tabelas próprias de geração.

- Removido o endpoint POST /v1/geracao-solar (Node-RED), que agora responde 405. A chave X-API-KEY só é aceita em POST /v1/servidor/ventilacao
- GET /v1/geracao-solar, /v1/geracao-solar/{ano}/{mes} e /v1/geracao-solar/{ano} agora consultam o banco do recorder do Home Assistant (tabelas states e statistics), em modo somente leitura e com pool próprio
- Total do dia passa a ser a última leitura do sensor de energia e não mais a maior. Quando o dia não tem estados, são usadas as estatísticas por hora (média de potência e total de energia)
- Nova resposta 503 "Histórico do Home Assistant indisponível" nos endpoints de geração solar quando o banco do HA está fora do ar ou não foi configurado
- Novas variáveis de ambiente HA_DATASOURCE_URL, HA_DATASOURCE_USERNAME e HA_DATASOURCE_PASSWORD (obrigatórias para a geração solar funcionar), além de HA_SENSOR_ENERGIA e HA_SENSOR_POTENCIA, que já têm valor padrão. Sugere-se usar um usuário do MariaDB só com SELECT
- Migração V18__remove_geracao_solar apaga as tabelas geracao e geracao_diaria. É destrutiva: vale fazer backup antes de aplicar no servidor
- Retiradas do banco/diagnostico.sql as verificações 32 e 33, que eram das tabelas de geração
- Testes atualizados e novo teste e2e HistoricoHomeAssistantE2ETest, com um banco do recorder de teste (dados fictícios) criado pelo e2e/rodar.sh

### 4.1.2 — 24/11/2026

Limpeza interna do código, sem mudança de comportamento para quem usa o sistema: foram removidos comentários e código sem uso.

- Removidos os comentários do código Java, dos testes, do application.yaml, do Dockerfile, do HAProxy e dos scripts e timers de monitoramento do host (internet, velocidade, SMART, host) e do e2e
- Removidos imports sem uso nos testes e o método findByUsuarioId, que não era usado, de FamiliaMembroRepository
- Removidas as linhas de cabeçalho com # das tabelas da OMS (peso.tsv, comprimento.tsv, perimetro.tsv)
- Removidos os comentários das migrações já existentes (db/crescimento V1, V2, V3, V6 e V7; db/migration V4 e V5; db/passagens V1 e V2). Isso muda o checksum do Flyway: vale conferir se a API sobe nos bancos onde essas versões já foram aplicadas, ou se vai ser preciso rodar flyway repair no servidor

### 4.1.1 — 24/11/2026

Colunas do banco renomeadas para nomes por extenso e padronizados (como criado_em), sem mudar os endpoints nem o JSON da API.

- Nova migration V17__nomes_das_colunas.sql: renomeia as colunas de compra (nm_produto → produto, vl_produto → valor, dt_compra → data_compra, nr_parcelas → numero_parcelas, dt_cadastrato → criado_em) e de compra_parcela (nr_parcela → numero, vl_parcela → valor, dt_parcela → data)
- Datas de cadastro padronizadas como criado_em/atualizado_em em categorias (created_at/updated_at), conta (dt_cadastro), crescimento.foto (criada_em) e passagens.alerta (em)
- Índice idx_compra_parcela_dt_parcela renomeado para ix_compra_parcela_data
- Entidades Compra, CompraParcela, Conta e Foto e as consultas de FiltroRepository e PassagensRepository ajustadas aos novos nomes, sem mudar os campos do JSON da API
- Migrations V4 (índices de compras) e V1 dos esquemas crescimento e passagens ajustadas para rodar tanto em banco novo quanto em banco já renomeado
- Script banco/diagnostico.sql e banco de teste e2e (estrutura.sql e dados.sql) atualizados com os novos nomes
- Migration V17 a ser aplicada no PostgreSQL do servidor junto com o deploy desta versão: a versão anterior da API não funciona depois da renomeação, e esta não funciona antes dela

### 4.1.0 — 24/11/2026

Esta versão cria um usuário próprio do banco para a API, com permissões mínimas e tempos-limite, e traz scripts para registrar e analisar as consultas lentas do PostgreSQL.

- Migração V16__usuario_da_api: cria o papel casa_app (LOGIN) com statement_timeout de 30s, lock_timeout de 10s e idle_in_transaction_session_timeout de 60s.
- Permissões do casa_app: leitura e escrita nas tabelas e sequências dos schemas public, crescimento e passagens, e só leitura em monitoramento. Os privilégios padrão já valem para tabelas novas criadas pelo postgres.
- Para a API usar o casa_app no servidor, falta definir a senha do papel (ALTER ROLE casa_app PASSWORD …) e trocar SPRING_DATASOURCE_USERNAME para casa_app. Enquanto isso não for feito, a API continua com o usuário atual.
- Novo script banco/operacao-1-configuracao.sql: registra no log as consultas com mais de 500ms (sem os parâmetros) e as esperas por lock, e inclui pg_stat_statements em shared_preload_libraries. O PostgreSQL precisa ser reiniciado depois.
- Novo script banco/operacao-2-estatisticas.sql: cria a extensão pg_stat_statements. Deve ser rodado depois do reinício.
- Nova consulta só de leitura banco/consultas-mais-lentas.sql: lista as 15 consultas que mais tomam tempo, com número de chamadas, média e taxa de acerto de cache.
- Testes e2e: a API agora sobe com o usuário casa_app, para confirmar que as permissões dele bastam. A estrutura de teste foi atualizada com a V16.

### 4.0.2 — 24/11/2026

O histórico de preços FIPE de um veículo agora sai em ordem cronológica confiável, e os valores são guardados com precisão de centavos.

- Corrigida a ordenação do histórico em GET /v1/carros/{codigo}: agora usa a nova coluna de data `mes` (meses em formato inválido vão para o fim), e não mais o recorte do texto `mes_referencia`
- Nova coluna gerada `mes` (date) em `monitoramento.carro`, calculada a partir de `mes_referencia` no formato MM/AAAA
- Coluna `valor` de `monitoramento.carro` convertida para numeric(12,2), e a API passa a tratá-la como BigDecimal em vez de Double
- Migração V15__carro_mes_e_valor.sql precisa ser aplicada no banco do servidor. Ela para com erro se algum valor não couber em numeric(12,2) e arredonda para 2 casas os valores que tiverem mais casas decimais
- Atualizados o teste de contrato do endpoint de carros e a estrutura do banco usada nos testes e2e

### 4.0.1 — 24/11/2026

A partir desta versão, o banco não deixa excluir uma categoria que ainda é usada por compras ou contas.

- Nova migração V14__categoria_em_uso_nao_sai.sql: as chaves estrangeiras compra.categoria_id e conta.categoria_id passam a usar ON DELETE RESTRICT para public.categorias.
- Removida a restrição antiga fk_compras_categoria e substituída por compra_categoria_id_fkey; conta_categoria_id_fkey é recriada só se hoje tiver outra regra de exclusão (a migração pode ser rodada mais de uma vez sem erro).
- Restrições criadas como NOT VALID e validadas depois, com lock_timeout de 5s, para não travar as tabelas por muito tempo.
- Ao tentar excluir uma categoria em uso, a API devolve 409 com a mensagem de registro ligado a outros dados.
- Migração V14 precisa ser aplicada no servidor. A validação falha se já houver compras ou contas apontando para categorias que não existem mais.
- Estrutura do banco dos testes e2e (estrutura.sql) atualizada com a V14.

### 4.0.0 — 24/11/2026

As compras deixam de guardar uma cópia do nome do cartão: o nome sai sempre do cadastro do cartão (tipo_lancamento), então um cartão renomeado aparece com o nome novo em todas as compras.

- Removido o campo nomeCartao da entidade Compra. O nome do cartão vem agora de tipo_lancamento.nome, e o campo nomeCartao continua igual nas respostas de /v1/compras.
- Filtros por cartão nas listagens de compras e parcelas e a lista de cartões dos filtros agora usam o nome do cadastro do cartão (join com tipo_lancamento) no lugar de compra.nm_cartao.
- Nova migração V12__compras_nome_do_cartao_opcional.sql: tira o NOT NULL de compra.nm_cartao. Precisa ser aplicada à mão no servidor ANTES do deploy desta versão.
- Nova migração V13__compras_sem_nome_do_cartao.sql (destrutiva, sem volta): apaga a coluna compra.nm_cartao. Deve ser aplicada à mão DEPOIS do deploy, e só quando a seção "Antes da V13" do banco/diagnostico.sql der 0.
- V6__compras_consistencia.sql ajustada para só preencher cartao_id a partir de nm_cartao se a coluna ainda existir, para poder ser reaplicada depois da V13.
- Diagnóstico (banco/diagnostico.sql): a verificação 5 (nome de cartão diferente do cadastro) virou uma seção separada "Antes da V13", que só roda enquanto a coluna nm_cartao existir.
- Testes unitários e e2e atualizados: estrutura.sql e dados.sql já sem nm_cartao, e o e2e confere que o nome do cartão vem do cadastro.

### 3.0.4 — 24/11/2026

As tabelas antigas que o sistema não usa mais vão para um schema separado, o `arquivo`. Os dados continuam lá, mas a estrutura em uso fica mais limpa.

- Nova migração V11__arquivo.sql: cria o schema `arquivo` e move para ele as tabelas sem uso public.transacao, public.lista_compra, public.rastreamento, public.rastreamento_detalhe, public.geracao_mensal, financa.cartao, financa.banco, investimento.tb_carteira e investimento.tb_investimento_renda_fixa. Os dados são mantidos.
- Removidos os schemas `financa` e `investimento` quando ficam vazios depois da mudança (sem tabelas, funções nem tipos).
- Migração a aplicar no banco do servidor: roda em uma transação com lock_timeout de 5s e pode ser executada mais de uma vez (IF EXISTS).
- Diagnóstico (banco/diagnostico.sql): retiradas as verificações 3 e 4, que comparavam tipo_lancamento com financa.cartao. A contagem de linhas agora lê as tabelas no schema `arquivo`.
- Estrutura dos testes e2e (estrutura.sql) atualizada com a migração V11.

### 3.0.3 — 24/11/2026

Esta versão deixa mais rápidas as consultas de energia, compras, contas e Crescimento com índices novos no banco, e remove do banco índices e restrições que estavam duplicados. A API não muda.

- Nova migração V10__indices.sql: cria os índices ix_geracao_data (geracao.data), ix_compra_cartao_id (compra.cartao_id) e ix_conta_categoria_id (conta.categoria_id), e depois roda ANALYZE nessas tabelas.
- Na V10, removidos os índices idx_categorias_nome e idx_categorias_ativo e a restrição pessoa_email_key. O e-mail da pessoa continua único pelo índice uq_pessoa_email (lower(email)), que já existia.
- Nova migração crescimento/V8__indices.sql: cria os índices ix_crianca_foto_id, ix_foto_familia_id e ix_registro_medicao_id no esquema crescimento.
- Os índices são criados com CREATE INDEX CONCURRENTLY e lock_timeout de 5s, sem travar as tabelas. No fim, cada script falha com uma mensagem se algum índice ficou inválido.
- No servidor: as duas migrações precisam ser aplicadas à mão e fora de uma transação (sem BEGIN e sem psql --single-transaction), porque CONCURRENTLY não roda dentro de transação.
- Atualizada a estrutura.sql dos testes e2e com o resultado das duas migrações.

### 3.0.2 — 24/11/2026

O banco passa a garantir regras de consistência em rendas, faturas pagas, contas, lançamentos, categorias e carros, e assim recusa dados fora do padrão.

- Nova migração V9__regras_de_consistencia.sql: competência sempre no dia 1 em renda_mensal, fatura_paga, conta (competencia_inicio e competencia_fim, quando houver) e conta_lancamento.
- Lançamento de conta agora fica coerente: com paga verdadeiro precisa ter data_pagamento, sem pagamento não pode ter data (ck_conta_lancamento_pagamento). numero_parcela, quando houver, precisa ser >= 1.
- Categorias: cor só no formato #RRGGBB (ck_categorias_cor) e ativo obrigatório (categorias_ativo_not_null).
- Novo índice único uq_carro_id em monitoramento.carro (id).
- A migração cria as restrições como NOT VALID e depois valida todas. Se ainda houver registro fora das regras, a validação falha e a transação inteira é desfeita.
- No servidor: a V9 é aplicada à mão, depois da V8. Antes, vale o usuário rodar o banco/diagnostico.sql para ver se há dados que quebram as regras. O NOT NULL com nome usado em categorias.ativo depende da versão do PostgreSQL, então também vale o usuário conferir isso.
- Removidas do banco/diagnostico.sql as checagens 18 a 26 e 29, que agora o próprio banco garante.
- Atualizada a estrutura do banco de testes e2e com a V9. Novo teste e2e cobre pagar e desfazer o pagamento de um lançamento (PATCH /v1/contas/lancamentos/{id}) e confirma que dataPagamento é limpa.

### 3.0.1 — 24/11/2026

Corrige a migração V6 das compras para que ela não falhe em bancos que ainda têm compras antigas sem cartão.

- Corrigida a migração V6__compras_consistencia.sql: a restrição compra_cartao_id_not_null (NOT NULL NOT VALID em compra.cartao_id) agora é criada no fim do script, depois de todos os UPDATE na tabela compra. Antes, os UPDATE seguintes podiam falhar nas linhas antigas que ainda tinham cartao_id nulo.
- Atualizada a estrutura do banco de testes e2e (estrutura.sql) com a mesma ordem da V6.
- Novo teste em MigrationsTest: falha quando um script tem UPDATE em uma tabela depois de um NOT NULL NOT VALID nessa mesma tabela.
- No servidor: a V6 precisa ser aplicada com a versão corrigida se ainda não foi. Se a versão anterior já foi aplicada, vale o usuário conferir se o controle de migrações reclama da alteração do arquivo.

### 3.0.0 — 23/11/2026

Agora cada compra fica ligada a uma pessoa cadastrada, não mais só ao nome digitado. O banco passa a garantir a consistência de compras, parcelas e cartões. Esta versão traz migrações destrutivas que precisam ser aplicadas à mão no servidor.

- Compras ligadas à pessoa pela nova coluna pessoa_id (chave estrangeira para pessoa), no lugar do nome digitado. O campo nomePessoaCompra continua igual na API.
- POST e PUT /v1/compras agora recusam, com erro 400, compra para nome sem pessoa cadastrada ("Não existe pessoa cadastrada com o nome …"). Quando a compra é dividida entre várias pessoas, nenhuma parte é gravada se uma delas não existir.
- Nome de pessoa agora é único, sem diferenciar maiúsculas (índice uq_pessoa_nome). O cadastro e a edição de pessoas recusam nome repetido. Ao renomear uma pessoa, as compras dela acompanham o novo nome.
- Excluir uma pessoa que ainda tem compras agora devolve 409 com mensagem genérica, sem detalhes do banco. Esse tratamento vale para qualquer violação de integridade.
- Migração V6__compras_consistencia.sql: cria e preenche pessoa_id e cartao_id; cria chaves estrangeiras, parcela única por número, exclusão de parcelas em cascata e checagens de número de parcelas >= 1. Falha se houver pessoas com o mesmo nome.
- Migração V7__compras_cartao_validado.sql: valida que toda compra tem cartão (cartao_id).
- Migração V8__compras_sem_nome_da_pessoa.sql (destrutiva): remove a coluna nm_pessoa_compra, o índice idx_compra_pessoa e o gatilho temporário. As migrações são aplicadas à mão, nesta ordem, e a V6 precisa rodar antes da implantação desta versão.
- Removidas do banco/diagnostico.sql as checagens do nome da pessoa nas compras. Testes ajustados ao fuso da casa e novos testes de unidade e e2e para compras, pessoas e erro 409.

### 2.0.19 — 23/11/2026

Adiciona um script de diagnóstico do banco PostgreSQL, somente leitura, que mostra quantidades de inconsistências e estatísticas de tabelas e índices para orientar a refatoração do banco.

- Novo script banco/diagnostico.sql: roda dentro de uma transação somente leitura (READ ONLY) e termina com ROLLBACK, então não altera nada no banco.
- 36 verificações de inconsistência que mostram só a quantidade de registros afetados, sem conteúdo: compras × tipo_lancamento/financa.cartao, nomes de pessoa, parcelas, competências fora do dia 1, contas e lançamentos, categorias, monitoramento.carro, geração solar e família de fotos/exames do Crescimento.
- Contagem de linhas das tabelas que podem ser arquivadas (public.transacao, lista_compra, rastreamento, geracao_mensal, financa.banco, financa.cartao, tabelas de investimento).
- Relatórios de tamanho e forma de leitura das tabelas, uso dos índices, período coberto pelas estatísticas, versão do PostgreSQL e configurações principais (shared_buffers, work_mem, autovacuum etc.).
- Teste E2E (e2e/rodar.sh) agora executa o diagnóstico contra a estrutura do banco de teste para garantir que o script continua válido.

### 2.0.18 — 23/11/2026

Refatoração interna da autenticação: o login passa a ficar em um pacote próprio, sem mudar endpoints nem o comportamento para quem usa o sistema.

- Novo pacote auth com AuthController, AuthService, AdminInicial, LoginInput, LoginResponse e UsuarioResponse, que saem de api/v1 e business/auth
- UsuarioLogado e UsuarioAutenticado movidos para o pacote pessoa; imports atualizados em Compra, Conta, Despesa, Fatura, Filtro e Renda
- Acesso a pessoas centralizado no PessoaService com os métodos porEmail, porId, porIds e definirComoAdmin, usados pelo login, pelo conversor de JWT, pelo admin inicial e pela identidade do Crescimento
- Lógica do GET /v1/auth/me (dados do usuário logado) levada do controller para AuthService.usuarioAtual, mantendo a mesma resposta
- Removidos imports que não eram usados em PessoaInput e PessoaRepository
- Testes ajustados à nova organização dos pacotes (AuthServiceTest, UsuarioLogadoTest, testes de contrato, segurança e serviços)

### 2.0.17 — 23/11/2026

Reorganiza o código da aba Passagens num pacote próprio, sem mudar o comportamento da API, e adiciona testes do cadastro de rotas.

- Pacote único com.kowalski.casaapi.passagens: o controller, os serviços, a entrada (RotaPassagemInput) e a resposta (PassagensResponse) das Passagens saíram de api.v1 e business e foram para esse pacote.
- Acesso ao banco separado nas classes PassagensRepository (robô, rotas, séries, pontos e alertas) e RotaPassagemRepository (criar, editar, renomear o histórico e remover rotas do schema passagens).
- Validação da rota extraída para a classe ConfiguracaoDaRota, sem mudança nas regras (aeroportos IATA, datas, janela e passageiros).
- PassagensService e RotasPassagemService passam a só aplicar as regras: aviso de robô desatualizado, nome de rota repetido, histórico que acompanha a rota ao renomear e remoção com ou sem histórico.
- Os endpoints GET /v1/passagens e /v1/passagens/rotas (POST, PUT e DELETE) continuam com o mesmo contrato. Nenhuma migração de banco nem configuração nova.
- Novos testes unitários do RotasPassagemService com o repositório simulado e teste e2e que cria, renomeia (levando junto os alertas) e remove uma rota, com um alerta de exemplo em e2e/dados.sql.

### 2.0.16 — 23/11/2026

Refatoração interna do monitoramento da internet, que passa a ficar no próprio pacote; para quem usa o sistema, nada muda.

- Monitoramento da internet (controller, service, repositório, leitor, amostra e respostas) reunido no pacote com.kowalski.casaapi.internet, seguindo a organização por funcionalidade
- Endpoints /v1 da internet sem mudança de contrato: mesmas rotas, parâmetros e respostas
- Data e hora padrão da internet (dia atual, coleta por minuto, limpeza de amostras antigas e aviso de dado desatualizado) passam a vir do relógio único da aplicação (Clock)
- Eventos da internet agora gravados pelo novo método ServidorService.registrarEventos, sem acessar direto o repositório do servidor
- Agregados de velocidade no InternetRepository trocados de Object[] por um record tipado (Velocidade)
- Testes da internet movidos para o novo pacote e ajustados aos novos construtores

### 2.0.15 — 23/11/2026

Reorganiza o código do monitoramento do servidor em um pacote próprio. Os endpoints, as respostas e as tabelas continuam iguais.

- Funcionalidade Servidor reunida no pacote com.kowalski.casaapi.servidor (controller, serviço, repositório, leitores e respostas), que antes ficavam espalhados por api/v1 e business/monitor
- MonitorService renomeado para ServidorService e MonitorRepository para ServidorRepository; os endpoints /v1/servidor (agora, host, eventos, dia, dias) seguem iguais
- Data e hora do monitoramento do servidor agora vêm do relógio central da aplicação (Clock) em vez de LocalDateTime.now()/Instant.now(): coleta, limpeza das amostras antigas, leitura ao vivo, datas padrão dos filtros e validade do status do host
- Consulta do último resumo do host no ServidorRepository passou a usar um record no lugar de Object[], sem mudar o resultado
- Monitoramento da internet ajustado para usar as classes do novo pacote servidor; funções auxiliares de leitura do JSON do LeitorHost agora são públicas
- Testes do monitoramento movidos para o novo pacote e testes de contrato e segurança atualizados para o ServidorService

### 2.0.14 — 23/11/2026

Reorganiza o código da ventilação do servidor em um pacote próprio e passa a usar o relógio central da aplicação para datas e horários, sem mudar os endpoints.

- Funcionalidade ventilação reunida no pacote com.kowalski.casaapi.ventilacao (VentilacaoController, VentilacaoService, VentilacaoRepository e VentilacaoResponse), saindo de api.v1 e business.monitor
- VentilacaoController e VentilacaoService passam a usar o Clock injetado (RelogioConfig, fuso da casa) em vez de LocalDate.now()/LocalDateTime.now() para o dia padrão, os registros, o aviso de leitura desatualizada e a limpeza de leituras antigas
- Consulta da última leitura em VentilacaoRepository passa a devolver Optional com o record Ultima em vez de Object[] nulo
- Testes VentilacaoTest, ContratoEndpointsTest e SecurityConfigTest ajustados ao novo pacote

### 2.0.13 — 23/11/2026

Reorganizadas as funcionalidades de despesas e filtros em pacotes próprios, sem mudar os endpoints, e incluídos testes de ponta a ponta para elas.

- Refatorada a funcionalidade de despesas no pacote despesa (DespesaController, DespesaService, DespesaRepository), com consulta JPQL tipada dos totais do mês no lugar do antigo DAO; o endpoint GET /v1/despesas/{ano} não muda.
- Refatorada a funcionalidade de filtros no pacote filtro (FiltroController, FiltroService, FiltroRepository), com as consultas de categorias, anos, meses, pessoas, cartões e tipos de lançamento reunidas em um só repositório; os endpoints /v1/filtros/* não mudam.
- Removidas as camadas antigas business/dao, business/service e api/v1 (interfaces e implementações de Despesa e Filtro).
- MensagemResponse movida para o pacote comum e convertida em record, mantendo o mesmo formato JSON.
- Serviços de despesas e filtros passaram a rodar em transação somente leitura.
- Novos testes e2e para GET /v1/despesas/{ano} e para todos os filtros das telas de compras, com dados de teste de compras, parcelas, categoria e tipo de lançamento em dados.sql.
- Teste unitário DespesaServiceImplTest renomeado para DespesaServiceTest e ajustado ao novo repositório.

### 2.0.12 — 23/11/2026

Esta versão reorganiza o módulo de compras em um pacote próprio, com as regras na entidade, e corrige as datas das parcelas de compras feitas no fim do mês.

- Compras reorganizadas no pacote próprio `compra` (controller, entidades, repositórios, DTOs e serviço juntos), seguindo a refatoração por funcionalidade. Os endpoints /v1 de compras continuam iguais.
- Regras levadas para as entidades: `Compra.nova`/`alterar` geram as parcelas, `CompraParcela.valorQueFalta` calcula o saldo restante e `CompraInput` passa a validar e dividir o valor entre as pessoas.
- Corrigida a data das parcelas de compras feitas no fim do mês: agora cada parcela é calculada a partir da data da compra (ex.: 31/01 gera 28/02, 31/03 e 30/04), e não mais encadeada mês a mês, o que fazia o dia cair para 28.
- Removidas as interfaces e implementações `CompraService`/`CompraServiceImpl` e `TipoLancamentoService`/`TipoLancamentoServiceImpl`, além da classe `util.Util`. O serviço de compras passa a consultar direto o `TipoLancamentoRepository`.
- Testes ajustados ao novo pacote (`CompraServiceTest`, `CompraResponseTest`) e novo `CompraTest`, que cobre a geração das parcelas, a alteração da compra e o valor que falta pagar.

### 2.0.11 — 23/11/2026

Reorganiza internamente o módulo de Contas, sem mudar os endpoints nem o comportamento para quem usa o sistema.

- Código de Contas reunido no pacote próprio `conta` (controller, entrada, resposta, entidades, repositórios e serviço), como já foi feito com pessoa, categoria, carro, geração, fatura e renda
- Regras de cadastro e edição da conta (descrição, tipo, valor, dia do vencimento, juros, parcelas e período) levadas para a entidade `Conta`, com o novo registro `DadosDaConta`
- Cálculo de parcela atual, parcelas restantes e saldo restante separado no novo registro `SituacaoDasParcelas`
- Baixa manual, correção da data de pagamento, registro do valor real e baixa automática no débito automático levados para `ContaLancamento`
- Interface `ContaService` e implementação `ContaServiceImpl` unidas em uma só classe `ContaService`
- Novo método `PessoaService.referencia` para buscar a dona da conta, devolvendo 404 com o id quando não existe
- Novos testes unitários da entidade `Conta` e do `PessoaService.referencia`; teste do serviço renomeado para `ContaServiceTest`

### 2.0.10 — 23/11/2026

Reorganização interna das funcionalidades de fatura e renda, sem mudança de comportamento para quem usa o sistema.

- Fatura reorganizada no pacote próprio `fatura` (controller, entrada, resposta, entidade FaturaPaga, repositório e serviço juntos); os endpoints não mudaram.
- Renda reorganizada no pacote próprio `renda` (controller, entrada, resposta, entidade RendaMensal, repositório e serviço juntos); os endpoints não mudaram.
- Removidas as interfaces FaturaService/RendaService e as implementações *ServiceImpl; agora cada funcionalidade tem um único serviço concreto.
- Novo método `garantirQueExiste` no PessoaService, usado por fatura e renda para retornar 404 quando a pessoa não existe.
- Montagem das respostas passada para FaturaResponse (`paga`/`naoPaga`) e RendaResponse (`de`/`semValor`), e regra de remoção da renda para RendaInput (`removeOValorDoMes`).
- Testes separados em FaturaServiceTest e RendaServiceTest (no lugar de FaturaERendaServiceImplTest), com novo teste para `garantirQueExiste` no PessoaServiceTest.

### 2.0.9 — 23/11/2026

A geração solar foi reorganizada em um módulo próprio, com consultas mais simples. Os endpoints e o formato das respostas continuam os mesmos.

- Refatorada a funcionalidade de geração solar: controller, entidades, repositórios, serviço e respostas agora ficam juntos no pacote geracao, e as interfaces de serviço separadas foram removidas
- Consultas de geração diária, mensal e anual trocadas de SQL nativo com EXTRACT/DATE por consultas JPA por intervalo de datas; tabelas geracao e geracao_diaria sem mudança e sem migração necessária
- Total anual em GET /v1/geracao/{ano} agora volta em ordem de mês (antes a ordem não era garantida)
- Registro de leitura (POST /v1/geracao) atualiza ou cria o total do dia dentro da mesma transação; consultas marcadas como somente leitura
- GeradoDTO convertido em record, com os mesmos campos gerado e potencia
- Testes de serviço, contrato, segurança e e2e ajustados ao novo pacote (GeracaoServiceTest substitui GeracaoServiceImplTest)

### 2.0.8 — 23/11/2026

A funcionalidade de carros (histórico FIPE) foi reorganizada no novo pacote próprio. Para quem usa a API, nada muda: o endpoint e o formato da resposta continuam iguais.

- Reorganizada a funcionalidade de carros no pacote próprio com.kowalski.casaapi.carro (entidade, repositório, serviço e controller), no lugar das camadas business/api.
- Endpoint GET /v1/carros/{codigoFipe} agora responde com o DTO CarroResponse, montado direto na consulta, sem expor a entidade JPA. Os campos do JSON continuam os mesmos.
- Removidas a interface CarroService e sua implementação separada. O serviço passou a ser uma classe única com transação somente leitura.
- Testes de contrato ampliados para conferir todos os campos da resposta de /v1/carros/{codigoFipe}.
- Novo teste e2e do histórico FIPE em ordem de mês de referência, com dados de exemplo na tabela monitoramento.carro do banco de teste.

### 2.0.7 — 23/11/2026

Refatoração interna que reúne o código de categorias em um pacote próprio, sem mudar o comportamento da API.

- Entidade Categorias e CategoriaRepository movidas para o novo pacote com.kowalski.casaapi.categoria
- Interface CategoriasService e CategoriasServiceImpl substituídas por uma única classe CategoriaService com o método buscar, com transação somente leitura
- Compras e contas passaram a usar o novo CategoriaService; continua a mesma resposta de "não encontrado" para categoria inexistente
- Novos testes unitários em CategoriaServiceTest e testes de compras e contas ajustados ao novo serviço

### 2.0.6 — 23/11/2026

Reorganiza o cadastro de pessoas num módulo próprio, sem mudar o comportamento nem o contrato da API.

- Pessoas reunidas no pacote `pessoa` (entidade, papel, repositório, serviço, controller e input), que antes ficavam espalhados pelas camadas `api`/`business`.
- Endpoints `/v1/pessoas` agora devolvem o novo DTO `PessoaResponse` em vez da entidade, com os mesmos campos (id, nome, email, papel, ativo, temAcesso) e ainda sem a senha.
- Regras da pessoa levadas para a entidade: `definirSenha` (mínimo de 8 caracteres, guarda só o hash), `alterarDados` (nome e e-mail obrigatórios, sem espaços nas pontas) e `tornarAdmin`.
- `PessoaService` passou de interface + implementação a uma classe única, que recebe o id e devolve 404 quando a pessoa não existe; o método `hash` saiu do `AuthService`.
- Admin inicial (`AUTH_ADMIN_EMAIL`) configurado pelas novas regras da entidade, sem mudança de comportamento.
- Testes novos `PessoaTest` e `PessoaServiceTest`, e teste e2e que confirma que trocar o e-mail para o de outra pessoa dá 400 e não altera nada.

### 2.0.5 — 23/11/2026

Refatoração interna: datas calculadas sempre no fuso de São Paulo, erros de validação com a mensagem do campo e classes comuns reunidas em um só pacote, sem mudar nenhuma rota da API.

- Novo relógio único da aplicação (RelogioConfig, fuso America/Sao_Paulo), que substitui o relógio próprio do Crescimento. Contas, compras, faturas, geração de energia e passagens agora usam esse relógio para "hoje" e para o mês atual.
- Corrigido o mês atual e a data de "hoje" (pagamento de fatura e de lançamento, débito automático, data de cadastro), que podiam sair errados perto da meia-noite quando o servidor roda em UTC.
- A data de cadastro da conta passou a ser definida pelo serviço ao criar a conta. O @PrePersist da entidade Conta foi removido.
- Erros de validação de corpo e de parâmetros (@Valid, @Min, @NotBlank…) agora respondem 400 com a mensagem do campo. Foi adicionada a dependência spring-boot-starter-validation.
- ApiExceptionHandler, ErroResponse, Competencias e as exceções RecursoNaoEncontradoException e MonitorIndisponivelException foram movidos para o pacote comum.
- Configurações da chave de integração (ApiKeyProperties, prefixo api) e de CORS (CorsProperties) convertidas em records com injeção por construtor. As propriedades api.key e app.cors.allowed-origins continuam as mesmas.
- @Transactional do Jakarta trocado pelo do Spring em CompraServiceImpl e GeracaoServiceImpl.
- Testes atualizados para usar relógio fixo. Novos testes para as mensagens de validação, para o mês atual no fuso da casa e para a data de cadastro da conta.

### 2.0.4 — 23/11/2026

A API passa a rodar no Java 25 e atende cada requisição em uma thread virtual, o que melhora o uso de recursos enquanto espera banco, disco e host.

- Java atualizado de 17 para 25 (java.version no pom.xml)
- Imagem Docker atualizada para maven:3.9-eclipse-temurin-25 no build e eclipse-temurin:25-jre-noble na execução; o deploy precisa reconstruir a imagem
- Threads virtuais ativadas (spring.threads.virtual.enabled: true no application.yaml), uma por requisição
- Lombok declarado em annotationProcessorPaths do maven-compiler-plugin, já que a partir do JDK 23 o processador de anotações não roda sozinho
- Build local e testes passam a exigir JDK 25

### 2.0.3 — 23/11/2026

Mais testes de contrato para os endpoints de contas, pessoas, servidor, internet, ventilação e passagens; o comportamento da API não muda.

- Testes de contrato para PUT /v1/contas/{id}, com e sem o parâmetro aPartirDe, e para PATCH /v1/contas/lancamentos/{id}
- Teste que garante que GET /v1/pessoas devolve os campos da pessoa sem expor o hash da senha
- Testes para GET /v1/servidor/host e GET /v1/servidor/eventos, incluindo o período padrão de 7 dias e o filtro de/ate
- Testes para os endpoints /v1/servidor/internet (agora, dia, dias e velocidade), incluindo os padrões de data e o erro 400 com data inválida
- Teste do período padrão de 30 dias em GET /v1/servidor/ventilacao/dias
- Testes para GET /v1/passagens (padrão de 30 dias) e para criar, editar e remover rotas em /v1/passagens/rotas, com e sem histórico

### 2.0.2 — 23/11/2026

Esta versão deixa o build da imagem Docker da API mais rápido e mais enxuto, sem mudar o comportamento do sistema.

- Novo arquivo .dockerignore, que deixa de fora do contexto de build: target, .git, .idea, .vscode, logs, .env/.env.* e e2e.
- Cache do Maven entre builds no Dockerfile (RUN --mount=type=cache em /root/.m2), para não baixar as dependências de novo a cada deploy. Para funcionar, o Docker precisa usar o BuildKit.
- Maven rodando em modo batch e sem log de download (-B -ntp) no build da imagem.
- Removido o label fixo version="1.0.0" da imagem.
- Comentário no Dockerfile indicando que a imagem é a mesma dos testes do commit e do e2e (maven:3.9-eclipse-temurin-17).

### 2.0.1 — 23/11/2026

Adiciona um teste automático que confere as migrations de banco antes do commit. Nada muda no comportamento da API.

- Novo teste MigrationsTest: confere se cada script em src/main/resources/db pode ser reaplicado sem erro, ou seja, se usa IF [NOT] EXISTS ou um bloco DO $$
- Verificação de que a tabela de migrations do README lista todos os scripts de db/migration e das outras pastas de db
- Verificação de que o banco dos testes e2e (src/test/resources/e2e/estrutura.sql) tem o resultado de todas as migrations: as tabelas e colunas criadas existem e as apagadas não existem
- Leitura do estrutura.sql nos dois formatos: o do pg_dump e o DDL CREATE TABLE IF NOT EXISTS acrescentado à mão. Inclui um teste próprio para esse recorte
- O teste só lê arquivos do repositório e não acessa nenhum banco. Não há migration nem configuração para aplicar no servidor

### 2.0.0 — 23/11/2026

O Crescimento ganha os exames da criança (PDF ou imagem) e deixa de ter o resumo do mês com IA: nenhum dado das crianças vai mais para serviços de IA.

- Novos endpoints de exames em /v1/crescimento/criancas/{criancaId}/exames: POST (multipart com arquivo, titulo, data e observacao), GET para listar, PUT /{id}, DELETE /{id} e GET /{id}/arquivo (com login, sem cache e com cabeçalhos noindex/nosniff).
- Exames aceitam PDF, JPG ou PNG até 25 MB. O tipo é reconhecido pelo conteúdo do arquivo, as imagens são regravadas em JPEG sem metadados (o GPS é removido) e o mesmo arquivo enviado de novo não é duplicado (jaExistia=true).
- Removidos os endpoints de resumo do mês e de perguntas à IA (/v1/crescimento/criancas/{criancaId}/resumos…), junto com a integração com o container casa-ia e o filtro que bloqueava a rede da IA.
- Removidas as configurações crescimento.ia.* (variáveis CRESCIMENTO_IA_URL, CRESCIMENTO_IA_SEGREDO, CRESCIMENTO_IA_TEMPO e CRESCIMENTO_IA_REDE_BLOQUEADA), que podem sair do ambiente do servidor.
- Migração V6__exames.sql: cria a tabela crescimento.exame. Precisa ser aplicada no servidor, e quem roda é o usuário.
- Migração V7__remove_ia.sql, destrutiva: apaga as tabelas crescimento.resumo_mes e crescimento.pergunta_ia, e com elas os resumos e as respostas já gerados. Também precisa ser aplicada no servidor pelo usuário.
- Excluir uma criança agora apaga também os exames dela e os arquivos. O armazenamento passa a aceitar arquivos .pdf, e a mensagem de limite de tamanho fala em arquivo, não mais só em foto.
- Novos testes dos exames e o teste SemIaTest, que falha se o código ou o pom.xml citarem serviços de IA. Os testes da IA foram removidos e a estrutura e2e foi atualizada.

### 1.2.0 — 22/11/2026

A Saúde do Servidor ganha o acompanhamento da internet, da ventilação e dos acessos pela VPN, e a API passa a ter o módulo Passagens, que cadastra as rotas do robô e mostra o histórico de preços.

- Novos endpoints GET /v1/servidor/internet, /dia, /dias e /velocidade: ping, jitter e perda até o roteador, o provedor, a Cloudflare e o Google; tempo de DNS; IP público; dados do Pi-hole; interface de rede; e testes de velocidade. As tabelas amostra_internet e teste_velocidade são criadas pela própria API. Há eventos para troca de IP, perda de pacotes seguida e velocidade baixa.
- Novos scripts casa-monitor-internet (a cada minuto) e casa-monitor-velocidade (a cada 4 h, cerca de 250 MB por teste), com seus .service e .timer em config/internet. Eles precisam ser instalados e ativados no host e gravam internet.json e velocidade.json na pasta do MONITOR_HOST_ARQUIVO.
- Novos endpoints POST/GET /v1/servidor/ventilacao, /dia e /dias. O POST recebe pelo X-API-KEY a leitura que o Home Assistant manda a cada minuto (tomada das ventoinhas e temperaturas) e grava na tabela amostra_ventilacao.
- Novos eventos de acesso pela VPN (Tailscale) em /v1/servidor/eventos: quando um aparelho começa ou para de acessar o servidor (com o tempo e o volume trocado) e quando um aparelho novo entra na tailnet. O casa-monitor-host agora coleta os aparelhos da tailnet.
- Novo módulo Passagens (só ADMIN): GET /v1/passagens traz as rotas, o histórico de preços por trecho e os alertas; POST /v1/passagens/rotas, PUT e DELETE /v1/passagens/rotas/{id} cadastram, editam, pausam e removem as rotas do robô de passagens.
- Migrações do schema passagens (V1__estrutura.sql e V2__rotas_pelo_casa.sql) precisam ser aplicadas à mão no Postgres. A V1 cria o usuário robo_passagens, cuja senha precisa ser definida no servidor.
- Espaço dos discos agora medido pelas montagens do host, que o casa-monitor-smart passa a gravar. Em MONITOR_DISCOS o caminho passa a ser o ponto de montagem no host. O eMMC do sistema agora aparece com desgaste, total gravado e erros do kernel, e o backup passa a usar o HD 320.
- Novos testes de ponta a ponta (e2e/rodar.sh e CasaApiE2ETest), que rodam contra PostgreSQL e MariaDB descartáveis em Docker, e novos testes unitários de internet, ventilação, VPN e passagens.

### 1.1.0 — 22/11/2026

Novo módulo Crescimento para acompanhar as crianças da família: medidas com curvas da OMS, diário, álbum, fotos, marcos do desenvolvimento, vacinas e agenda.

- Famílias e crianças em /v1/crescimento/familias e /v1/crescimento/criancas/{id}, com membros nos papéis RESPONSAVEL ou LEITOR; o usuário do módulo é a pessoa logada no casa
- Medidas em /medicoes, com avaliação pelas tabelas da OMS em /resumo e curvas em /curvas/{indicador}
- Diário com pesagens, momentos e consultas (/registros e /linha-do-tempo) e álbum com mêsversários, primeiras vezes e momentos especiais (/album)
- Fotos enviadas por multipart (até 25 MB), guardadas em disco nas versões original, média e mini; o arquivo da foto é servido por link assinado com HMAC e prazo de validade, sem precisar de login
- Marcos do desenvolvimento (/marcos), cartão de vacinas com doses extras (/vacinas) e agenda com vacinas atrasadas ou dos próximos 60 dias, retorno marcado e próximo mêsversário (/agenda)
- Novas variáveis de ambiente, todas com valor padrão: CRESCIMENTO_FOTOS_DIRETORIO, CRESCIMENTO_LINK_SEGREDO, CRESCIMENTO_LINK_VALIDADE e CRESCIMENTO_FOTO_MAX_MEGAPIXELS. A pasta das fotos precisa ter o arquivo .armazenamento-crescimento
- Migrações a aplicar à mão no servidor, em ordem: src/main/resources/db/crescimento/V1__estrutura.sql até V3__marcos_e_vacinas.sql (criam o schema crescimento)

### 1.0.1 — 22/11/2026

Inclui as tabelas de referência de crescimento infantil da OMS (2006), que servirão de base para acompanhar peso, comprimento/estatura e perímetro cefálico de crianças de 0 a 5 anos.

- Nova tabela de referência crescimento/oms/peso.tsv com os parâmetros LMS de peso por idade da OMS, por sexo e dia de vida (0 a 1826 dias)
- Nova tabela de referência crescimento/oms/comprimento.tsv com os parâmetros LMS de comprimento/estatura por idade: comprimento deitado até 730 dias e estatura em pé a partir de 731 dias, como orienta a Caderneta da Criança
- Nova tabela de referência crescimento/oms/perimetro.tsv com os parâmetros LMS de perímetro cefálico por idade, por sexo e dia de vida
- Dados obtidos do repositório oficial WorldHealthOrganization/anthro, com a fonte e as colunas descritas no cabeçalho de cada arquivo
