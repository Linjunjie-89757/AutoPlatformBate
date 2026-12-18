import assert from 'node:assert/strict';
import { once } from 'node:events';
import { createServer } from 'node:http';
import { test } from 'node:test';

import { createRunnerTaskPoller } from './platformTaskPoller.mjs';

test('retries transient registration failures without losing the pairing code', async () => {
  let registrationCount = 0;
  let pullCount = 0;
  const server = createServer(async (request, response) => {
    const body = await readJson(request);
    if (request.url === '/api/public/local-runner/register') {
      registrationCount += 1;
      assert.equal(body.pairingCode, 'PAIRING-CODE');
      if (registrationCount === 1) {
        sendJson(response, 503, { success: false, data: null, message: 'Platform unavailable' });
        return;
      }
      sendJson(response, 200, {
        success: true,
        data: { runnerId: 'runner-created', runnerToken: 'runner-token' },
      });
      return;
    }

    if (request.url === '/api/public/local-runner/tasks/pull') {
      pullCount += 1;
      sendJson(response, 200, { success: true, data: { hasTask: false, pollIntervalMs: 1000 } });
      return;
    }

    sendJson(response, 404, { success: false, message: 'Not found' });
  });
  await listen(server);

  const poller = createRunnerTaskPoller();
  try {
    const started = await poller.start({
      apiBaseUrl: `http://127.0.0.1:${server.address().port}/api`,
      installId: 'registration-retry',
      pairingCode: 'PAIRING-CODE',
      intervalMs: 1000,
    });

    assert.match(started.poller.lastError, /Platform unavailable/);
    await waitFor(() => registrationCount === 2 && pullCount === 1);
    assert.equal(poller.status().poller.runnerId, 'runner-created');
    assert.equal(poller.status().poller.lastError, null);
  } finally {
    poller.stop();
    await closeServer(server);
  }
});

test('re-registers after the platform rejects a runner token', async () => {
  let registrationCount = 0;
  let pullCount = 0;
  const server = createServer(async (request, response) => {
    const body = await readJson(request);
    if (request.url === '/api/public/local-runner/tasks/pull') {
      pullCount += 1;
      if (pullCount === 1) {
        sendJson(response, 400, { success: false, data: null, message: 'Runner token is invalid' });
        return;
      }
      assert.equal(body.runnerToken, 'fresh-token');
      sendJson(response, 200, { success: true, data: { hasTask: false, pollIntervalMs: 1000 } });
      return;
    }

    if (request.url === '/api/public/local-runner/register') {
      registrationCount += 1;
      assert.equal(body.installId, 'test-install');
      assert.equal(body.pairingCode, 'ONE-TIME-CODE');
      assert.equal(body.runnerToken, null);
      sendJson(response, 200, {
        success: true,
        data: { runnerId: 'runner-refreshed', runnerToken: 'fresh-token' },
      });
      return;
    }

    sendJson(response, 404, { success: false, message: 'Not found' });
  });
  await listen(server);

  const poller = createRunnerTaskPoller();
  try {
    await poller.start({
      apiBaseUrl: `http://127.0.0.1:${server.address().port}/api`,
      installId: 'test-install',
      runnerId: 'runner-stale',
      runnerToken: 'stale-token',
      pairingCode: 'ONE-TIME-CODE',
      intervalMs: 1000,
    });

    await waitFor(() => pullCount === 2 && registrationCount === 1 && poller.status().poller?.lastError === null);
    assert.equal(registrationCount, 1);
    assert.equal(pullCount, 2);
    assert.equal(poller.status().poller.runnerId, 'runner-refreshed');
  } finally {
    poller.stop();
    await closeServer(server);
  }
});

test('increases the retry delay after consecutive platform failures', async () => {
  const pullTimes = [];
  const server = createServer(async (request, response) => {
    await readJson(request);
    if (request.url === '/api/public/local-runner/tasks/pull') {
      pullTimes.push(Date.now());
      sendJson(response, 503, { success: false, data: null, message: 'Platform unavailable' });
      return;
    }
    sendJson(response, 404, { success: false, message: 'Not found' });
  });
  await listen(server);

  const poller = createRunnerTaskPoller();
  try {
    await poller.start({
      apiBaseUrl: `http://127.0.0.1:${server.address().port}/api`,
      runnerId: 'runner-test',
      runnerToken: 'runner-token',
      intervalMs: 1000,
    });

    await waitFor(() => pullTimes.length >= 3, 8000);
    assert.ok(pullTimes[1] - pullTimes[0] >= 700);
    assert.ok(pullTimes[2] - pullTimes[1] >= 1400);
  } finally {
    poller.stop();
    await closeServer(server);
  }
});


test('stops the task when the final result acknowledgement reports cancellation', async () => {
  let taskPulled = false;
  const resultReports = [];
  const server = createServer(async (request, response) => {
    const body = await readJson(request);
    if (request.url === '/api/public/local-runner/tasks/pull') {
      if (taskPulled) {
        sendJson(response, 200, { success: true, data: { hasTask: false, pollIntervalMs: 1000 } });
        return;
      }
      taskPulled = true;
      sendJson(response, 200, {
        success: true,
        data: {
          hasTask: true,
          task: {
            runId: 'run-final-cancel',
            taskType: 'UNSUPPORTED_TASK',
            executionToken: 'execution-token',
            maskingRules: [],
          },
        },
      });
      return;
    }
    if (request.url === '/api/public/local-runner/tasks/run-final-cancel/status') {
      sendJson(response, 200, { success: true, data: { accepted: true, status: body.status } });
      return;
    }
    if (request.url === '/api/public/local-runner/tasks/run-final-cancel/logs') {
      sendJson(response, 200, { success: true, data: { accepted: true, status: 'RUNNING' } });
      return;
    }
    if (request.url === '/api/public/local-runner/tasks/run-final-cancel/result') {
      resultReports.push(body);
      sendJson(response, 200, { success: true, data: { accepted: false, status: 'CANCELED' } });
      return;
    }
    sendJson(response, 404, { success: false, message: 'Not found' });
  });
  await listen(server);

  const poller = createRunnerTaskPoller();
  try {
    await poller.start({
      apiBaseUrl: `http://127.0.0.1:${server.address().port}/api`,
      runnerId: 'runner-test',
      runnerToken: 'runner-token',
      intervalMs: 1000,
    });

    await waitFor(() => poller.status().poller?.stoppedCount === 1);
    assert.equal(resultReports.length, 1);
    assert.match(poller.status().poller.lastStoppedMessage, /取消|停止/);
    assert.equal(poller.status().poller.completedCount, 0);
  } finally {
    poller.stop();
    await closeServer(server);
  }
});


test('retries transient final result reporting before completing the task', async () => {
  let taskPulled = false;
  let resultAttempts = 0;
  const server = createServer(async (request, response) => {
    const body = await readJson(request);
    if (request.url === '/api/public/local-runner/tasks/pull') {
      if (taskPulled) {
        sendJson(response, 200, { success: true, data: { hasTask: false, pollIntervalMs: 1000 } });
        return;
      }
      taskPulled = true;
      sendJson(response, 200, {
        success: true,
        data: {
          hasTask: true,
          task: {
            runId: 'run-final-retry',
            taskType: 'UNSUPPORTED_TASK',
            executionToken: 'execution-token',
            maskingRules: [],
          },
        },
      });
      return;
    }
    if (request.url === '/api/public/local-runner/tasks/run-final-retry/status') {
      sendJson(response, 200, { success: true, data: { accepted: true, status: body.status } });
      return;
    }
    if (request.url === '/api/public/local-runner/tasks/run-final-retry/logs') {
      sendJson(response, 200, { success: true, data: { accepted: true, status: 'RUNNING' } });
      return;
    }
    if (request.url === '/api/public/local-runner/tasks/run-final-retry/result') {
      resultAttempts += 1;
      if (resultAttempts < 3) {
        sendJson(response, 503, { success: false, message: 'Platform temporarily unavailable' });
        return;
      }
      sendJson(response, 200, { success: true, data: { accepted: true, status: body.status } });
      return;
    }
    sendJson(response, 404, { success: false, message: 'Not found' });
  });
  await listen(server);

  const poller = createRunnerTaskPoller();
  try {
    await poller.start({
      apiBaseUrl: `http://127.0.0.1:${server.address().port}/api`,
      runnerId: 'runner-test',
      runnerToken: 'runner-token',
      intervalMs: 1000,
    });

    await waitFor(() => poller.status().poller?.completedCount === 1);
    assert.equal(resultAttempts, 3);
    assert.equal(poller.status().poller.failedCount, 0);
  } finally {
    poller.stop();
    await closeServer(server);
  }
});

async function listen(server) {
  server.listen(0, '127.0.0.1');
  await once(server, 'listening');
}

async function closeServer(server) {
  if (!server.listening) {
    return;
  }
  server.closeAllConnections();
  await new Promise((resolve, reject) => {
    server.close(error => error ? reject(error) : resolve());
  });
}

async function readJson(request) {
  const chunks = [];
  for await (const chunk of request) {
    chunks.push(chunk);
  }
  const text = Buffer.concat(chunks).toString('utf8');
  return text ? JSON.parse(text) : {};
}

function sendJson(response, statusCode, body) {
  response.writeHead(statusCode, { 'Content-Type': 'application/json' });
  response.end(JSON.stringify(body));
}

async function waitFor(predicate, timeoutMs = 5000) {
  const deadline = Date.now() + timeoutMs;
  while (Date.now() < deadline) {
    if (predicate()) {
      return;
    }
    await new Promise(resolve => setTimeout(resolve, 20));
  }
  throw new Error('Timed out waiting for expected runner poller state');
}
