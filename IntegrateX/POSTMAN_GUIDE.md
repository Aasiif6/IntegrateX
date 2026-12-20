# IntegrateX: Postman Testing Guide

Base URL: `http://localhost:8080`

For every request with a body: Body tab > **raw** > type **JSON**. Postman then sets `Content-Type: application/json` for you.

Seed data IDs after the first start: integrations **1** Payment Gateway (POST), **2** Customer Directory (GET), **3** Order Service (POST), **4** Legacy Inventory Sync (inactive). Transactions **1-5** (failed ones are **2** and **5**). Webhook event `evt_1001` already exists.

These "expected" results come from reading the code, not from a recorded run. Compare them with what you actually get and report any difference.

---

## 1. Integrations

**Create** `POST /api/integrations` (expect **201**)
```json
{
  "name": "Test Payments",
  "endpointUrl": "http://localhost:8080/mock-api/payments",
  "httpMethod": "POST",
  "description": "Created from Postman",
  "active": true
}
```

**Validation error** `POST /api/integrations` (expect **400** with `fieldErrors`)
```json
{
  "name": "",
  "endpointUrl": "ftp://wrong",
  "httpMethod": "POST"
}
```

**Duplicate name**: send the "Create" request twice (second one expects **409**).

**List** `GET /api/integrations` (expect **200**)

**Get one** `GET /api/integrations/1` (expect **200**); `GET /api/integrations/999` (expect **404**)

**Update / deactivate** `PUT /api/integrations/1` (expect **200**)
```json
{
  "name": "Payment Gateway",
  "endpointUrl": "http://localhost:8080/mock-api/payments",
  "httpMethod": "POST",
  "description": "Processes customer payments (mock API).",
  "active": false
}
```
Set `"active": true` again afterwards, otherwise execute calls on integration 1 will be rejected.

**Delete** `DELETE /api/integrations/{id}` (expect **204**). Delete the integration you created, not a seeded one. Its transaction history is deleted with it.

---

## 2. Execute an integration

The body is the raw JSON payload sent to the target API. Execute always returns **200** when the call was attempted. Check `status` inside the response.

**Successful payment** `POST /api/integrations/1/execute`
```json
{ "orderId": "ORD-2001", "amount": 1500, "currency": "INR" }
```
Expect `status: SUCCESS`, `httpStatusCode: 200`.

**Declined payment** `POST /api/integrations/1/execute`
```json
{ "orderId": "ORD-2002", "amount": 999999, "currency": "INR" }
```
Expect `status: FAILED`, `httpStatusCode: 422`.

**Simulated gateway error** `POST /api/integrations/1/execute`
```json
{ "orderId": "ORD-2003", "amount": 100, "simulate": "FAIL" }
```
Expect `status: FAILED`, `httpStatusCode: 500`.

**GET integration** `POST /api/integrations/2/execute` with an empty body. Expect `SUCCESS` and the customer list.

**Create an order** `POST /api/integrations/3/execute`
```json
{ "customerId": "CUST-001", "item": "Keyboard", "quantity": 2 }
```
Expect `SUCCESS`, `httpStatusCode: 201`.

**Inactive integration** `POST /api/integrations/4/execute` (expect **400**)

**Unknown integration** `POST /api/integrations/999/execute` (expect **404**)

---

## 3. Transactions

| Request | Expect |
|---|---|
| `GET /api/transactions` | All, newest first |
| `GET /api/transactions?status=FAILED` | Only failed |
| `GET /api/transactions?search=payment` | Matches integration name, error text or ID |
| `GET /api/transactions?status=SUCCESS&search=order` | Both filters combined |
| `GET /api/transactions?status=BOGUS` | **400** |
| `GET /api/transactions/1` | One transaction with request and response JSON |
| `GET /api/transactions/failed` | Only failed |
| `GET /api/transactions/999` | **404** |

---

## 4. Retry

`POST /api/transactions/5/retry` (no body). Transaction 5 is a seeded failure whose payload uses `CUST-404`, so the mock API answers 404 and it stays `FAILED` with `retryCount` rising. The same record is updated, no new one is created.

`POST /api/transactions/1/retry` (expect **400**, because only FAILED transactions can be retried).

To see a retry succeed: execute a failing payment on integration 1 (the `simulate: FAIL` payload would fail again, because retry reuses the original payload), so use the app's frontend or edit data if you want a pass-on-retry demo. Retry always replays the stored payload.

---

## 5. Dashboard

`GET /api/dashboard/stats` (expect **200**). With untouched seed data: 4 integrations, 3 active, 5 transactions, 3 successful, 2 failed, 60.0%.

---

## 6. Webhooks

**New event** `POST /api/webhooks/receive` (expect **201**)
```json
{
  "eventId": "evt_3001",
  "eventType": "order.created",
  "data": { "orderId": "ORD-7001", "amount": 1200 }
}
```

**Duplicate**: send the same request again (expect **409**, "was already received"). Also try `evt_1001`, which is seeded.

**Missing eventId** (expect **400**)
```json
{ "eventType": "order.created" }
```

**Invalid JSON** with body `not json` (expect **400**)

**List** `GET /api/webhooks` (newest first)

---

## 7. Mock APIs (called directly)

| Request | Expect |
|---|---|
| `POST /mock-api/payments` `{"orderId":"A1","amount":500}` | **200**, `APPROVED` |
| `POST /mock-api/payments` `{"orderId":"A2","amount":200000}` | **422**, `DECLINED` |
| `POST /mock-api/payments` `{"simulate":"FAIL"}` | **500** |
| `POST /mock-api/payments` `{"orderId":"A3"}` | **400**, amount required |
| `GET /mock-api/customers` | **200**, three customers |
| `GET /mock-api/customers?id=CUST-002` | **200**, one customer |
| `GET /mock-api/customers?id=NOPE` | **404** |
| `POST /mock-api/orders` `{"customerId":"CUST-001","item":"Mouse","quantity":1}` | **201**, `CREATED` |
| `POST /mock-api/orders` `{"customerId":"CUST-404","item":"Mouse","quantity":1}` | **404** |
| `POST /mock-api/orders` `{"customerId":"CUST-001","item":"Mouse","quantity":0}` | **400** |

---

## Error response shape
```json
{
  "timestamp": "2026-12-20T10:15:30.123",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "path": "/api/integrations",
  "fieldErrors": { "name": "Name is required" }
}
```