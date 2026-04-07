import http from 'k6/http';
import { check, sleep } from 'k6';
import encoding from 'k6/encoding';
import { Counter, Gauge } from 'k6/metrics';

const APP_URL = __ENV.APP_URL || 'http://localhost:8080';
const RABBIT_API_URL = __ENV.RABBIT_API_URL || 'http://localhost:15672/api';
const RABBIT_USER = __ENV.RABBIT_USER || 'guest';
const RABBIT_PASS = __ENV.RABBIT_PASS || 'guest';
const RABBIT_VHOST = __ENV.RABBIT_VHOST || '/';

const POLL_TIMEOUT_MS = Number(__ENV.POLL_TIMEOUT_MS || 20000);
const POLL_INTERVAL_MS = Number(__ENV.POLL_INTERVAL_MS || 500);
const DEBUG_LOGS = (__ENV.DEBUG_LOGS || 'false').toLowerCase() === 'true';

const QUEUES = [
  'orders.inventory.queue',
  'orders.audit.queue',
  'orders.notification.queue',
  'orders.dlq',
];

const queueMessages = new Gauge('rabbit_queue_messages');
const queueMessagesReady = new Gauge('rabbit_queue_messages_ready');
const queueMessagesUnacked = new Gauge('rabbit_queue_messages_unacked');
const queuePublishTotal = new Gauge('rabbit_queue_publish_total');
const queueDeliverTotal = new Gauge('rabbit_queue_deliver_total');

const ordersCreated = new Counter('orders_created_total');
const ordersCompleted = new Counter('orders_completed_total');
const ordersFailed = new Counter('orders_failed_total');
const ordersNotFinal = new Counter('orders_not_final_total');

export const options = {
  scenarios: {
    order_flow: {
      executor: 'ramping-arrival-rate',
      startRate: 2,
      timeUnit: '1s',
      preAllocatedVUs: 10,
      maxVUs: 50,
      stages: [
        { target: 5, duration: '30s' },
        { target: 15, duration: '1m' },
        { target: 15, duration: '1m' },
        { target: 0, duration: '20s' },
      ],
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.05'],
    http_req_duration: ['p(95)<2000'],
  },
};

function rabbitAuthHeaders() {
  const token = encoding.b64encode(`${RABBIT_USER}:${RABBIT_PASS}`);
  return {
    Authorization: `Basic ${token}`,
    Accept: 'application/json',
  };
}

function queueStatsUrl(queueName) {
  const encodedVhost = encodeURIComponent(RABBIT_VHOST);
  const encodedQueue = encodeURIComponent(queueName);
  return `${RABBIT_API_URL}/queues/${encodedVhost}/${encodedQueue}`;
}

function fetchQueueStats(queueName) {
  const response = http.get(queueStatsUrl(queueName), {
    headers: rabbitAuthHeaders(),
    tags: { endpoint: 'rabbit_queue_stats', queue: queueName },
  });

  const ok = check(response, {
    [`rabbit queue ${queueName} stats status is 200`]: (r) => r.status === 200,
  });

  if (!ok) {
    return null;
  }

  const body = response.json();
  const messageStats = body.message_stats || {};

  queueMessages.add(body.messages || 0, { queue: queueName });
  queueMessagesReady.add(body.messages_ready || 0, { queue: queueName });
  queueMessagesUnacked.add(body.messages_unacknowledged || 0, { queue: queueName });
  queuePublishTotal.add(messageStats.publish || 0, { queue: queueName });
  queueDeliverTotal.add(messageStats.deliver_get || 0, { queue: queueName });

  if (DEBUG_LOGS) {
    console.log(
      `[QUEUE] ${queueName} | messages=${body.messages || 0} | ready=${body.messages_ready || 0} | unacked=${body.messages_unacknowledged || 0} | publish=${messageStats.publish || 0} | deliver_get=${messageStats.deliver_get || 0}`
    );
  }

  return {
    messages: body.messages || 0,
    ready: body.messages_ready || 0,
    unacked: body.messages_unacknowledged || 0,
    publish: messageStats.publish || 0,
    deliverGet: messageStats.deliver_get || 0,
  };
}

function fetchAllQueueStats() {
  const stats = {};
  for (const queue of QUEUES) {
    stats[queue] = fetchQueueStats(queue);
  }
  return stats;
}

function createOrderPayload() {
  const suffix = `${__VU}-${__ITER}-${Date.now()}`;
  return {
    customerName: `customer-${suffix}`,
    productName: `product-${Math.floor(Math.random() * 50) + 1}`,
    quantity: Math.floor(Math.random() * 5) + 1,
  };
}

function waitForFinalStatus(orderId) {
  const startedAt = Date.now();

  while (Date.now() - startedAt < POLL_TIMEOUT_MS) {
    const response = http.get(`${APP_URL}/api/orders/${orderId}`, {
      tags: { endpoint: 'get_order_by_id' },
    });

    const valid = check(response, {
      'get order by id status is 200': (r) => r.status === 200,
    });

    if (!valid) {
      sleep(POLL_INTERVAL_MS / 1000);
      continue;
    }

    const order = response.json();
    if (order.status === 'COMPLETED' || order.status === 'FAILED') {
      return order.status;
    }

    sleep(POLL_INTERVAL_MS / 1000);
  }

  return 'NOT_FINAL';
}

function logTransitDelta(startStats, endStats) {
  for (const queue of QUEUES) {
    const before = startStats[queue];
    const after = endStats[queue];

    if (!before || !after) {
      console.log(`[TRANSIT] ${queue} | sem dados suficientes para calcular delta`);
      continue;
    }

    console.log(
      `[TRANSIT] ${queue} | Δpublish=${after.publish - before.publish} | Δdeliver_get=${after.deliverGet - before.deliverGet} | current_messages=${after.messages}`
    );
  }
}

export function setup() {
  const initialStats = fetchAllQueueStats();
  console.log('[SETUP] Snapshot inicial das filas coletado.');
  return { initialStats };
}

export default function () {
  const payload = createOrderPayload();

  const createResponse = http.post(`${APP_URL}/api/orders`, JSON.stringify(payload), {
    headers: {
      'Content-Type': 'application/json',
    },
    tags: { endpoint: 'create_order' },
  });

  const created = check(createResponse, {
    'create order status is 201': (r) => r.status === 201,
    'create order has id': (r) => {
      if (r.status !== 201) return false;
      const body = r.json();
      return !!body.id;
    },
  });

  if (!created) {
    fetchAllQueueStats();
    sleep(1);
    return;
  }

  ordersCreated.add(1);

  const createdOrder = createResponse.json();
  const finalStatus = waitForFinalStatus(createdOrder.id);

  if (finalStatus === 'COMPLETED') {
    ordersCompleted.add(1);
  } else if (finalStatus === 'FAILED') {
    ordersFailed.add(1);
  } else {
    ordersNotFinal.add(1);
  }

  fetchAllQueueStats();
  sleep(0.2);
}

export function teardown(data) {
  const finalStats = fetchAllQueueStats();
  console.log('[TEARDOWN] Snapshot final das filas coletado.');
  logTransitDelta(data.initialStats, finalStats);
}
