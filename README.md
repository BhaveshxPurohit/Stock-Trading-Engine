# Stock Trading Engine

A high-performance, multithreaded stock trading engine implemented in Java with lock-free data structures for optimal performance in high-frequency trading scenarios.

## Features

- **Lock-Free Architecture**: Utilizes lock-free linked lists to eliminate synchronization bottlenecks
- **Priority-Based Order Matching**: Orders are processed based on priority levels (HIGH, MEDIUM, LOW)
- **Real-Time Order Matching**: Automatically matches buy and sell orders when price conditions are met
- **Order Cancellation**: Cancel individual orders by ID with thread-safe operations
- **Live Market Data Feed**: Simulates real-time price movements for realistic trading scenarios
- **REST API Interface**: Complete HTTP API for external order management and monitoring
- **Order Book Depth Visualization**: Real-time view of buy/sell order depths by ticker
- **Comprehensive Logging & Metrics**: Detailed logging with performance metrics and analytics
- **Multithreaded Support**: Simulates multiple concurrent stockbrokers trading simultaneously
- **Popular Stock Support**: Pre-configured with major tech stocks (AAPL, GOOGL, MSFT, AMZN, etc.)
- **Atomic Operations**: Ensures thread-safe operations without performance penalties

## Architecture

### Core Components

1. **Order**: Enhanced order objects with unique IDs, priority levels, and timestamps
2. **OrderBook**: Main engine with priority-based matching and cancellation support
3. **PriorityLockFreeList**: Multi-level lock-free lists supporting priority-based ordering
4. **MarketDataFeed**: Real-time market data simulation with dynamic price updates
5. **TradingAPI**: REST API server with comprehensive endpoint coverage
6. **Logger**: Structured logging system with multiple log levels
7. **MetricsCollector**: Real-time performance and trading analytics
8. **EnhancedSimulator**: Advanced simulation with realistic trading patterns

### Key Technical Details

- **Concurrency**: Lock-free implementation using atomic compare-and-swap operations
- **API Performance**: Async HTTP server supporting concurrent API requests
- **Data Persistence**: In-memory order book with real-time metrics collection
- **Priority Levels**: HIGH, MEDIUM, LOW with automatic priority-based processing

## Getting Started

### Prerequisites

- Java 8 or higher
- Any Java IDE or command line tools

### Compilation

```bash
# Navigate to the project directory
cd src

# Compile the Java source
javac StockTradingEngine.java

# Run the application
java StockTradingEngine
```


## Usage Example

### Java API

```java
// Create an order book
OrderBook book = new OrderBook();

// Add high priority buy order: 10 shares of AAPL at $150
book.addOrder(OrderType.BUY, "AAPL", 10, 150.0, Priority.HIGH);

// Add medium priority sell order: 10 shares of AAPL at $149
book.addOrder(OrderType.SELL, "AAPL", 10, 149.0, Priority.MEDIUM);

// Match orders (will execute since buy price >= sell price)
book.matchOrders("AAPL");

// Cancel an order by ID
book.cancelOrder("AAPL", orderId);

// View order book depth
book.printOrderBookDepth("AAPL");
```

### REST API

```bash
# Add a new order
curl -X POST "http://localhost:8080/api/orders?type=BUY&ticker=AAPL&quantity=100&price=150.50&priority=HIGH"

# Cancel an order
curl -X DELETE "http://localhost:8080/api/orders/cancel?ticker=AAPL&orderId=123"

# View order book depth
curl -X GET "http://localhost:8080/api/depth?ticker=AAPL"

# Get trading metrics
curl -X GET "http://localhost:8080/api/metrics"
```

## Performance Characteristics

- **High Throughput**: Lock-free design enables thousands of orders per second
- **Priority Processing**: High-priority orders get preferential matching treatment
- **Low Latency**: Minimal blocking operations for real-time trading with microsecond precision logging
- **Thread Safety**: Concurrent access without data corruption across all components
- **Memory Efficient**: Lazy deletion and efficient data structures with real-time garbage collection
- **API Scalability**: Concurrent HTTP request handling with non-blocking I/O
- **Real-time Analytics**: Live metrics collection with minimal performance overhead

## Project Structure

```
StockTradingEngine/
├── src/
│   └── StockTradingEngine.java    # Enhanced trading engine with all features
├── examples/
│   └── api_demo.sh               # REST API demonstration script
├── bin/                          # Compiled bytecode
├── lib/                         # Dependencies (currently none)
├── .gitignore                   # Git ignore patterns
└── README.md                    # This file
```

## API Endpoints

| Method | Endpoint | Description | Parameters |
|--------|----------|-------------|------------|
| POST | `/api/orders` | Add new order | `type`, `ticker`, `quantity`, `price`, `priority` |
| DELETE | `/api/orders/cancel` | Cancel order | `ticker`, `orderId` |
| GET | `/api/depth` | View order book depth | `ticker` |
| GET | `/api/metrics` | Get trading metrics | None |

## Running the Demo

1. **Compile and run the engine:**
   ```bash
   cd src
   javac StockTradingEngine.java
   java StockTradingEngine
   ```

2. **In another terminal, run the API demo:**
   ```bash
   chmod +x examples/api_demo.sh
   ./examples/api_demo.sh
   ```


## Implemented Features ✅

- [x] **Priority-based order matching** - HIGH, MEDIUM, LOW priority levels
- [x] **Order cancellation functionality** - Cancel orders by unique ID
- [x] **Real market data feeds** - Live price simulation with realistic movements
- [x] **REST API endpoints** - Complete HTTP API for order management
- [x] **Order book depth visualization** - Real-time depth charts by ticker
- [x] **Comprehensive logging and metrics** - Structured logging with performance analytics
