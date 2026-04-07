# Stress Test (k6) - Trânsito entre filas RabbitMQ

Este script cria pedidos via API e observa métricas das filas RabbitMQ para validar trânsito de mensagens entre:

- `orders.inventory.queue`
- `orders.audit.queue`
- `orders.notification.queue`
- `orders.dlq`

## Pré-requisitos

1. Subir infraestrutura e aplicação:

```bash
docker compose up -d
./mvnw spring-boot:run
```

2. Ter `k6` instalado.

## Execução padrão

```bash
k6 run stress/order-queues-transit.k6.js
```

## Execução com parâmetros

```bash
APP_URL=http://localhost:8080 \
RABBIT_API_URL=http://localhost:15672/api \
RABBIT_USER=guest \
RABBIT_PASS=guest \
RABBIT_VHOST=/ \
POLL_TIMEOUT_MS=25000 \
POLL_INTERVAL_MS=500 \
DEBUG_LOGS=true \
k6 run stress/order-queues-transit.k6.js
```

## O que validar no resultado

- Taxa de falhas HTTP baixa (`http_req_failed`).
- Pedidos em estado final (`orders_completed_total` + `orders_failed_total`).
- Deltas de `publish` e `deliver_get` nas filas no bloco `[TRANSIT]` do `teardown`.
- Crescimento de `orders_failed_total` e métricas da `orders.dlq` quando houver falhas simuladas do `InventoryConsumer`.
