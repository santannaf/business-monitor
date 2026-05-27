# business-monitor

Monitor funcional/de negócio em formato MVP. Cada monitoria executa um `GET` HTTP em um cadenciamento próprio, valida o payload via JSONPath e expõe o resultado em um dashboard de cards com auto-refresh.

## Stack

- Java 25 (toolchain Gradle)
- Spring Boot 4.0.6 + Spring MVC + `RestClient`
- `@ConfigurationProperties` para declaração de monitorias
- `ThreadPoolTaskScheduler` + `CronTrigger` para agendamento dinâmico
- `com.jayway.jsonpath:json-path` para validação de payload
- Frontend estático em HTML + CSS + JavaScript (sem framework)
- JUnit 5 + Mockito + WireMock para testes

## Execução local

```bash
./gradlew bootRun
```

ou empacotar e executar o JAR único:

```bash
./gradlew bootJar
java -jar build/libs/monitor-0.0.1-SNAPSHOT.jar
```

A aplicação sobe na porta `8080`.

- Dashboard: <http://localhost:8080/>
- API: <http://localhost:8080/api/monitors>

> Não abra `src/main/resources/static/index.html` diretamente via `file://`, IDE live-server ou outro host estático: o frontend faz `fetch` em caminhos relativos a partir da própria origem, então só funciona quando servido pelo Spring Boot.

## Mesma porta

Dashboard estático e API REST compartilham a mesma origem: tudo é servido pelo Spring Boot embutido na porta definida por `server.port` (padrão `8080`).

- Recursos estáticos: `/`, `/css/app.css`, `/js/app.js`.
- API: `/api/**`.
- Alterar `server.port=9090` move dashboard e API juntos para a nova porta.
- CORS NÃO está habilitado intencionalmente: o MVP só suporta consumo em same-origin. Abrir a UI fora do Spring Boot (ex.: `file://`, IDE live-server, Nginx em outra porta) faz o frontend tentar bater a API em outra origem e falhar.

O teste `StaticDashboardSameOriginIT` cobre essa garantia: `/`, `/css/app.css`, `/js/app.js` e `/api/config/dashboard` precisam responder `200` na mesma porta.

## Configuração de monitorias

Todas as monitorias são declaradas em `src/main/resources/application.properties` sob o prefixo `business-monitor.monitors[i]`. Para adicionar, alterar ou desabilitar uma monitoria, edite o arquivo e reinicie a aplicação.

Bloco mínimo de uma monitoria:

```properties
business-monitor.monitors[0].id=saldo-alocado-conciliacao-diaria
business-monitor.monitors[0].team=Saldo Alocado
business-monitor.monitors[0].name=Conciliacao Diaria
business-monitor.monitors[0].description=Valida se a conciliacao diaria foi executada
business-monitor.monitors[0].enabled=true
business-monitor.monitors[0].severity=URGENT
business-monitor.monitors[0].schedule.cron=0 */1 * * * *
business-monitor.monitors[0].request.method=GET
business-monitor.monitors[0].request.url=http://servico-interno/saldo/conciliacao
business-monitor.monitors[0].request.connect-timeout-millis=2000
business-monitor.monitors[0].request.read-timeout-millis=5000
business-monitor.monitors[0].validation.expected-http-status=200
business-monitor.monitors[0].validation.json-path=$.status
business-monitor.monitors[0].validation.operator=EQUALS
business-monitor.monitors[0].validation.expected-value=OK
```

Para desabilitar sem remover, basta marcar `enabled=false`. Monitorias desabilitadas não são agendadas, mas continuam visíveis no dashboard como `Aguardando primeira execução` e podem ser executadas manualmente via API.

### Severidade

`URGENT` ou `ALERT`. Apenas metadado para a UI.

### Cron

Usa o formato do Spring `CronExpression` com 6 campos (`segundo minuto hora dia-mês mês dia-semana`).

Exemplos:

| Cron                | Significado      |
|---------------------|------------------|
| `* * * * * *`       | a cada segundo   |
| `0 */1 * * * *`     | a cada minuto    |
| `0 */5 * * * *`     | a cada 5 minutos |
| `0 0 * * * *`       | a cada hora      |
| `0 0 9 * * MON-FRI` | dias úteis às 9h |

### Operadores

| Operador       | Descrição                                                                           |
|----------------|-------------------------------------------------------------------------------------|
| `EQUALS`       | Valor do JSONPath deve ser igual a `expected-value` (compara texto/número/booleano) |
| `NOT_EQUALS`   | Valor do JSONPath deve ser diferente de `expected-value`                            |
| `GREATER_THAN` | Valor numérico do JSONPath maior que `expected-value`                               |
| `LESS_THAN`    | Valor numérico do JSONPath menor que `expected-value`                               |
| `EXISTS`       | Apenas exige que o JSONPath resolva para um nó não nulo (não usa `expected-value`)  |

### Configurações globais

```properties
business-monitor.dashboard.application-name=Business Monitor
business-monitor.dashboard.refresh-interval-seconds=60
business-monitor.scheduler.pool-size=4
business-monitor.scheduler.time-zone=America/Sao_Paulo
```

## API REST

| Método  | Caminho                      | Descrição                                                                |
|---------|------------------------------|--------------------------------------------------------------------------|
| `GET`   | `/api/monitors`              | Lista todas as monitorias com status atual                               |
| `GET`   | `/api/monitors?team={time}`  | Filtra por time                                                          |
| `GET`   | `/api/monitors/{id}`         | Detalhe completo da monitoria                                            |
| `GET`   | `/api/teams`                 | Lista os times com contagem                                              |
| `POST`  | `/api/monitors/{id}/execute` | Executa a monitoria sob demanda e retorna o detalhe atualizado           |
| `GET`   | `/api/config/dashboard`      | Retorna o `applicationName` e o `refreshIntervalSeconds` para o frontend |

Execução manual via `curl`:

```bash
curl -X POST http://localhost:8080/api/monitors/saldo-alocado-conciliacao-diaria/execute
```

## Estados

Apenas `OK` e `NOT_OK`. Enquanto uma monitoria nunca tiver executado, ela aparece como `Aguardando primeira execução` no dashboard (flag `awaitingFirstExecution=true`).

## Testes

```bash
./gradlew test
```

Cobertura inclui:

- Unitários: validador JSON, operadores, validador de configuração, serviço de execução, serviço de agendamento, repositório em memória, controller MVC.
- Integração: contexto Spring carregado com 4 monitorias, REST end-to-end com WireMock, cliente HTTP com timeouts/erros de conexão, scheduler executando cron rápido em sandbox.

## Limitações do MVP

- Estado mantido apenas em memória — reiniciar a aplicação reinicia tudo para `Aguardando primeira execução`.
- Alterar/adicionar/desabilitar monitoria exige editar `application.properties` e reiniciar (sem CRUD mutável via REST).
- Sem histórico de execuções, sem auditoria.
- Sem autenticação ou autorização — pensado para uso interno.
- Sem alertas externos (Slack, e-mail, PagerDuty etc.).
- Sem persistência em banco, Kafka, Redis ou WebSocket.

## Evoluções futuras (fora do MVP)

- Persistência opcional de histórico (`H2`/`Postgres`).
- CRUD via REST para gerenciamento sem reinício.
- Push de alertas para canais externos.
- Notificações por WebSocket no dashboard.
- Autenticação corporativa (SSO).
- Métricas via Micrometer/Prometheus.
