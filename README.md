# Rinha de Backend 2025

## Sobre o Desafio

A Rinha de Backend 2025 consiste em construir um sistema que intermedia pagamentos entre clientes e dois serviços de processamento (Payment Processors). O objetivo é processar o máximo de pagamentos utilizando o serviço com menor taxa, enquanto o sistema lida com instabilidades e falhas dos processadores externos.

### Regras Principais
- **2 Payment Processors externos**: um principal (taxa menor) e um fallback (taxa maior)
- **Consistência**: dados devem bater com os processadores externos (35% de multa em inconsistências)

## Arquitetura da Solução

### Stack Tecnológica
- **Backend**: Java + Spring Boot
- **Banco de Dados**: PostgreSQL
- **Mensageria**: RabbitMQ
- **Load Balancer**: Nginx
- **Containerização**: Docker + Docker Compose

### Diagrama de Fluxo
![Diagrama](Diagrama.png)

### Componentes

#### 1. API REST (Spring Boot)
Responsável por receber requisições e fornecer respostas imediatas.

**Endpoints:**
- `POST /payments`: Recebe solicitação de pagamento
- `GET /payments/{id}`: Consulta status de um pagamento
- `GET /payments-summary`: Retorna estatísticas agregadas

#### 2. PostgreSQL
Armazena todos os pagamentos processados.

**Schema básico:**
```sql
CREATE TABLE payments (
    correlation_id UUID PRIMARY KEY,
    amount DECIMAL(15,2) NOT NULL,
    requested_at TIMESTAMP NOT NULL,
    status VARCHAR(20) NOT NULL,
    processor_used VARCHAR(20),
    fee DECIMAL(15,2),
    created_at TIMESTAMP DEFAULT NOW()
);
```

#### 3. RabbitMQ
Gerencia processamento assíncrono dos pagamentos nos processadores externos.

**Filas:**
- `payments.queue`: Fila principal de processamento
- `payments.dlq`: Dead Letter Queue com 5 tentativas de retry

#### 4. Health-Check Service
Background service que consulta saúde dos Payment Processors a cada 5 segundos (respeitando rate limit).

**Cache em memória:**
```java
{
  "default": {
    "healthy": true,
    "delay": 150,
    "lastCheck": "2025-01-11T10:30:00Z"
  },
  "fallback": {
    "healthy": true,
    "delay": 200,
    "lastCheck": "2025-01-11T10:30:05Z"
  }
}
```

#### 5. Circuit Breaker (Resilience4j)
Protege o sistema contra falhas em cascata dos processadores.

**Configuração:**
- Após 5 falhas consecutivas → abre circuito
- Aguarda 10s antes de tentar novamente
- Redireciona automaticamente para fallback

#### 6. Nginx (Load Balancer)
Distribui requisições entre 2 instâncias da aplicação usando round-robin.

## Fluxo Detalhado de Pagamento

### 1. Cliente Envia Pagamento
```bash
POST http://localhost:9999/payments
Content-Type: application/json

{
  "correlationId": "4a7901b8-7d26-4d9d-aa19-4dc1c7cf60b3",
  "amount": 19.90
}
```

### 2. API Processa Sincronamente
- Valida UUID do `correlationId`
- Valida que `amount` é maior que zero
- Gera timestamp `requestedAt`
- Insere registro no PostgreSQL com status `PENDING`
- Publica mensagem no RabbitMQ

### 3. API Retorna Imediatamente
```json
HTTP 200 OK

{
  "correlationId": "4a7901b8-7d26-4d9d-aa19-4dc1c7cf60b3",
  "amount": 19.90,
  "requestedAt": "2025-01-11T12:34:56.000Z"
}
```

### 4. Consumer Processa Assincronamente
1. **Consulta health-check do cache**
    - Default processor está saudável e rápido?

2. **Tenta Default Processor (taxa menor)**
    - Sucesso → atualiza PostgreSQL (`COMPLETED`, taxa = 0.01)
    - Falha → Circuit Breaker detecta problema

3. **Se falhar, tenta Fallback Processor (taxa maior)**
    - Sucesso → atualiza PostgreSQL (`COMPLETED`, taxa = 0.02)
    - Falha → mensagem vai para DLQ

4. **DLQ com Retry Exponencial**
    - Tentativa 1: aguarda 5s
    - Tentativa 2: aguarda 10s
    - Tentativa 3: aguarda 20s
    - Tentativa 4: aguarda 40s
    - Tentativa 5: aguarda 80s
    - Após 5 falhas → marca como `FAILED`

### Executar Testes
```bash
# Navegar para diretório de testes
cd rinha-test/

# Executar k6
k6 run script.js

# Com dashboard
export K6_WEB_DASHBOARD=true
k6 run script.js
```

## Endpoints da API

### POST /payments
Processa um novo pagamento.

**Request:**
```json
{
  "correlationId": "uuid-v4",
  "amount": 19.90
}
```

**Response:**
```json
{
  "correlationId": "uuid-v4",
  "amount": 19.90,
  "requestedAt": "2025-01-11T12:34:56.000Z"
}
```

### GET /payments/{id}
Consulta status de um pagamento específico.

**Response:**
```json
{
  "correlationId": "uuid-v4",
  "amount": 19.90,
  "requestedAt": "2025-01-11T12:34:56.000Z"
}
```

### GET /payments-summary
Retorna estatísticas consolidadas.

**Query Parameters (opcionais):**
- `from`: timestamp ISO 8601
- `to`: timestamp ISO 8601

**Response:**
```json
{
  "totalRequests": 43236,
  "totalAmount": 415542345.98,
  "totalFee": 415542.98,
  "feePerTransaction": 0.01
}
```

## Configurações

### docker-compose.yml
```yaml
services:
  postgres:
    image: postgres:16-alpine
    environment:
      POSTGRES_PASSWORD: postgres
      POSTGRES_DB: rinha
      
  rabbitmq:
    image: rabbitmq:3.13-management-alpine
    ports:
      - "15672:15672" 
      
  app1:
    build: .
    ports:
      - "8081:8080"
    depends_on:
      - postgres
      - rabbitmq  
      
  app2:
    build: .
    ports:
      - "8082:8080"
    depends_on:
      - postgres
      - rabbitmq
      
  nginx:
    image: nginx:alpine
    ports:
      - "9999:9999"
    volumes:
      - ./nginx.conf:/etc/nginx/nginx.conf
```

### application.yml
```yaml
spring:
  datasource:
    url: jdbc:postgresql://postgres:5432/rinha
    username: postgres
    password: postgres
    
  rabbitmq:
    host: rabbitmq
    port: 5672
    username: guest
    password: guest
    
server:
  port: 8080
  
payment:
  processors:
    default:
      url: http://default-processor:8080
      fee: 0.01
    fallback:
      url: http://fallback-processor:8080
      fee: 0.02
```