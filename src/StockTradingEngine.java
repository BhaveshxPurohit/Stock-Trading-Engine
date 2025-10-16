import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.io.*;
import java.net.*;
import com.sun.net.httpserver.*;

public class StockTradingEngine {
    private static final int MAX_TICKERS = 1024;
    private static final Random rand = new Random();
    private static final AtomicLong orderIdGenerator = new AtomicLong(1);
    private static final Logger logger = new Logger();
    private static final MetricsCollector metrics = new MetricsCollector();
    private static final MarketDataFeed marketDataFeed = new MarketDataFeed();

    enum OrderType { BUY, SELL }
    enum Priority { HIGH, MEDIUM, LOW }

    static class Logger {
        private final DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");
        
        void log(String level, String message) {
            String timestamp = LocalDateTime.now().format(formatter);
            System.out.printf("[%s] [%s] %s%n", timestamp, level, message);
        }
        
        void info(String message) { log("INFO", message); }
        void warn(String message) { log("WARN", message); }
        void error(String message) { log("ERROR", message); }
        void debug(String message) { log("DEBUG", message); }
    }

    static class MetricsCollector {
        private final AtomicLong totalOrdersProcessed = new AtomicLong(0);
        private final AtomicLong totalMatches = new AtomicLong(0);
        private final AtomicLong totalVolume = new AtomicLong(0);
        private final AtomicDouble totalValue = new AtomicDouble(0.0);
        private final ConcurrentHashMap<String, AtomicLong> tickerVolumes = new ConcurrentHashMap<>();
        private final long startTime = System.currentTimeMillis();
        
        void recordOrder() { totalOrdersProcessed.incrementAndGet(); }
        void recordMatch(int quantity, double price, String ticker) {
            totalMatches.incrementAndGet();
            totalVolume.addAndGet(quantity);
            totalValue.addAndGet(quantity * price);
            tickerVolumes.computeIfAbsent(ticker, k -> new AtomicLong(0)).addAndGet(quantity);
        }
        
        void printMetrics() {
            long runtime = System.currentTimeMillis() - startTime;
            System.out.println("\n=== TRADING METRICS ===");
            System.out.printf("Runtime: %d ms%n", runtime);
            System.out.printf("Orders Processed: %d%n", totalOrdersProcessed.get());
            System.out.printf("Total Matches: %d%n", totalMatches.get());
            System.out.printf("Total Volume: %d shares%n", totalVolume.get());
            System.out.printf("Total Value: $%.2f%n", totalValue.get());
            System.out.printf("Orders/sec: %.2f%n", totalOrdersProcessed.get() * 1000.0 / runtime);
            
            System.out.println("\nTop Volume by Ticker:");
            tickerVolumes.entrySet().stream()
                .sorted(Map.Entry.<String, AtomicLong>comparingByValue((a, b) -> 
                    Long.compare(b.get(), a.get())))
                .limit(5)
                .forEach(e -> System.out.printf("  %s: %d shares%n", e.getKey(), e.getValue().get()));
        }
    }

    static class MarketDataFeed {
        private final ConcurrentHashMap<String, Double> currentPrices = new ConcurrentHashMap<>();
        private final String[] tickers = {"AAPL", "GOOGL", "MSFT", "AMZN", "META", "TSLA", "NVDA", "JPM", "JNJ", "V"};
        
        public MarketDataFeed() {
            // Initialize with realistic stock prices
            currentPrices.put("AAPL", 150.0);
            currentPrices.put("GOOGL", 2500.0);
            currentPrices.put("MSFT", 300.0);
            currentPrices.put("AMZN", 3300.0);
            currentPrices.put("META", 250.0);
            currentPrices.put("TSLA", 800.0);
            currentPrices.put("NVDA", 400.0);
            currentPrices.put("JPM", 150.0);
            currentPrices.put("JNJ", 170.0);
            currentPrices.put("V", 220.0);
            
            startPriceUpdates();
        }
        
        private void startPriceUpdates() {
            ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);
            scheduler.scheduleAtFixedRate(() -> {
                for (String ticker : tickers) {
                    double currentPrice = currentPrices.get(ticker);
                    // Simulate realistic price movements (±2%)
                    double change = (rand.nextDouble() - 0.5) * 0.04 * currentPrice;
                    double newPrice = Math.max(1.0, currentPrice + change);
                    currentPrices.put(ticker, newPrice);
                }
            }, 1, 1, TimeUnit.SECONDS);
        }
        
        public double getCurrentPrice(String ticker) {
            return currentPrices.getOrDefault(ticker, 100.0);
        }
        
        public String[] getAllTickers() {
            return tickers.clone();
        }
    }

    static class Order {
        final long id;
        final OrderType type;
        final String ticker;
        final Priority priority;
        int quantity;
        final double price;
        boolean active;
        final long timestamp;

        Order(OrderType type, String ticker, int quantity, double price, Priority priority) {
            this.id = orderIdGenerator.getAndIncrement();
            this.type = type;
            this.ticker = ticker;
            this.quantity = quantity;
            this.price = price;
            this.priority = priority;
            this.active = true;
            this.timestamp = System.currentTimeMillis();
            logger.debug(String.format("Created order ID:%d %s %d %s @ $%.2f [%s]", 
                id, type, quantity, ticker, price, priority));
        }
        
        @Override
        public String toString() {
            return String.format("Order{id=%d, %s %d %s @ $%.2f [%s]}", 
                id, type, quantity, ticker, price, priority);
        }
    }

    static class OrderNode {
        Order order;
        volatile OrderNode next;

        OrderNode(Order order) {
            this.order = order;
        }
    }

    static class PriorityLockFreeList {
        private volatile OrderNode[] heads; // One head per priority level
        
        public PriorityLockFreeList() {
            heads = new OrderNode[Priority.values().length];
        }

        void add(Order order) {
            OrderNode newNode = new OrderNode(order);
            int priorityIndex = order.priority.ordinal();
            
            while (true) {
                OrderNode oldHead = heads[priorityIndex];
                newNode.next = oldHead;
                if (swapHead(priorityIndex, oldHead, newNode)) break;
            }
        }

        private boolean swapHead(int priorityIndex, OrderNode expected, OrderNode newHead) {
            // Simple compare-and-swap simulation
            synchronized(this) {
                if (heads[priorityIndex] == expected) {
                    heads[priorityIndex] = newHead;
                return true;
            }
            return false;
            }
        }

        OrderNode getFirst() {
            // Return highest priority orders first
            for (OrderNode head : heads) {
                if (head != null) return head;
            }
            return null;
        }
        
        List<OrderNode> getAllOrdersForDepth() {
            List<OrderNode> allOrders = new ArrayList<>();
            for (OrderNode head : heads) {
                OrderNode current = head;
                while (current != null) {
                    if (current.order.active) {
                        allOrders.add(current);
                    }
                    current = current.next;
                }
            }
            return allOrders;
        }
        
        boolean cancelOrder(long orderId) {
            for (OrderNode head : heads) {
                OrderNode current = head;
                while (current != null) {
                    if (current.order.id == orderId && current.order.active) {
                        current.order.active = false;
                        logger.info("Cancelled order ID: " + orderId);
                        return true;
                    }
                    current = current.next;
                }
            }
            return false;
        }
    }

    static class OrderBook {
        private final ConcurrentHashMap<String, PriorityLockFreeList> buyOrders;
        private final ConcurrentHashMap<String, PriorityLockFreeList> sellOrders;

        OrderBook() {
            buyOrders = new ConcurrentHashMap<>();
            sellOrders = new ConcurrentHashMap<>();
        }

        void addOrder(OrderType type, String ticker, int quantity, double price, Priority priority) {
            metrics.recordOrder();
            Order newOrder = new Order(type, ticker, quantity, price, priority);

            if (type == OrderType.BUY) {
                buyOrders.computeIfAbsent(ticker, k -> new PriorityLockFreeList()).add(newOrder);
            } else {
                sellOrders.computeIfAbsent(ticker, k -> new PriorityLockFreeList()).add(newOrder);
            }
            
            logger.info(String.format("Added order: %s", newOrder));
        }

        void matchOrders(String ticker) {
            PriorityLockFreeList buyList = buyOrders.get(ticker);
            PriorityLockFreeList sellList = sellOrders.get(ticker);
            
            if (buyList == null || sellList == null) return;

            OrderNode buyNode = buyList.getFirst();
            OrderNode sellNode = sellList.getFirst();

            while (buyNode != null && sellNode != null) {
                Order buy = buyNode.order;
                Order sell = sellNode.order;

                if (!buy.active || !sell.active) {
                    if (!buy.active) buyNode = buyNode.next;
                    if (!sell.active) sellNode = sellNode.next;
                    continue;
                }

                if (buy.price >= sell.price) {
                    int matched = Math.min(buy.quantity, sell.quantity);
                    buy.quantity -= matched;
                    sell.quantity -= matched;

                    double executionPrice = sell.price; // Price improvement for buyer
                    metrics.recordMatch(matched, executionPrice, ticker);
                    
                    logger.info(String.format("TRADE EXECUTED: %d shares of %s at $%.2f " +
                        "(Buy Order ID:%d, Sell Order ID:%d)", 
                        matched, ticker, executionPrice, buy.id, sell.id));

                    if (buy.quantity == 0) {
                        buy.active = false;
                        buyNode = buyNode.next;
                    }
                    if (sell.quantity == 0) {
                        sell.active = false;
                        sellNode = sellNode.next;
                    }
                } else {
                    break;
                }
            }
        }
        
        boolean cancelOrder(String ticker, long orderId) {
            PriorityLockFreeList buyList = buyOrders.get(ticker);
            PriorityLockFreeList sellList = sellOrders.get(ticker);
            
            return (buyList != null && buyList.cancelOrder(orderId)) ||
                   (sellList != null && sellList.cancelOrder(orderId));
        }
        
        void printOrderBookDepth(String ticker) {
            System.out.println("\n=== ORDER BOOK DEPTH: " + ticker + " ===");
            double currentPrice = marketDataFeed.getCurrentPrice(ticker);
            System.out.printf("Current Market Price: $%.2f%n", currentPrice);
            
            PriorityLockFreeList buyList = buyOrders.get(ticker);
            PriorityLockFreeList sellList = sellOrders.get(ticker);
            
            System.out.println("\nSELL ORDERS (ASK):");
            if (sellList != null) {
                List<OrderNode> sellNodes = sellList.getAllOrdersForDepth();
                sellNodes.stream()
                    .sorted((a, b) -> Double.compare(a.order.price, b.order.price))
                    .limit(5)
                    .forEach(node -> System.out.printf("  $%.2f x %d [%s]%n", 
                        node.order.price, node.order.quantity, node.order.priority));
            }
            
            System.out.println("----------------");
            
            System.out.println("BUY ORDERS (BID):");
            if (buyList != null) {
                List<OrderNode> buyNodes = buyList.getAllOrdersForDepth();
                buyNodes.stream()
                    .sorted((a, b) -> Double.compare(b.order.price, a.order.price))
                    .limit(5)
                    .forEach(node -> System.out.printf("  $%.2f x %d [%s]%n", 
                        node.order.price, node.order.quantity, node.order.priority));
            }
            System.out.println("=================================\n");
        }
    }

    static class TradingAPI {
        private final OrderBook orderBook;
        private HttpServer server;
        
        TradingAPI(OrderBook orderBook) {
            this.orderBook = orderBook;
        }
        
        void startServer() throws IOException {
            server = HttpServer.create(new InetSocketAddress(8080), 0);
            
            // Add order endpoint
            server.createContext("/api/orders", exchange -> {
                if ("POST".equals(exchange.getRequestMethod())) {
                    handleAddOrder(exchange);
                } else {
                    sendResponse(exchange, 405, "Method not allowed");
                }
            });
            
            // Cancel order endpoint
            server.createContext("/api/orders/cancel", exchange -> {
                if ("DELETE".equals(exchange.getRequestMethod())) {
                    handleCancelOrder(exchange);
                } else {
                    sendResponse(exchange, 405, "Method not allowed");
                }
            });
            
            // Order book depth endpoint
            server.createContext("/api/depth", exchange -> {
                if ("GET".equals(exchange.getRequestMethod())) {
                    handleOrderBookDepth(exchange);
                } else {
                    sendResponse(exchange, 405, "Method not allowed");
                }
            });
            
            // Metrics endpoint
            server.createContext("/api/metrics", exchange -> {
                if ("GET".equals(exchange.getRequestMethod())) {
                    handleMetrics(exchange);
                } else {
                    sendResponse(exchange, 405, "Method not allowed");
                }
            });
            
            server.setExecutor(Executors.newFixedThreadPool(10));
            server.start();
            logger.info("Trading API server started on port 8080");
        }
        
        private void handleAddOrder(HttpExchange exchange) throws IOException {
            try {
                String query = exchange.getRequestURI().getQuery();
                Map<String, String> params = parseQuery(query);
                
                OrderType type = OrderType.valueOf(params.get("type"));
                String ticker = params.get("ticker");
                int quantity = Integer.parseInt(params.get("quantity"));
                double price = Double.parseDouble(params.get("price"));
                Priority priority = Priority.valueOf(params.getOrDefault("priority", "MEDIUM"));
                
                orderBook.addOrder(type, ticker, quantity, price, priority);
                orderBook.matchOrders(ticker);
                
                sendResponse(exchange, 200, "{\"status\":\"success\",\"message\":\"Order added\"}");
            } catch (Exception e) {
                sendResponse(exchange, 400, "{\"status\":\"error\",\"message\":\"" + e.getMessage() + "\"}");
            }
        }
        
        private void handleCancelOrder(HttpExchange exchange) throws IOException {
            try {
                String query = exchange.getRequestURI().getQuery();
                Map<String, String> params = parseQuery(query);
                
                String ticker = params.get("ticker");
                long orderId = Long.parseLong(params.get("orderId"));
                
                boolean cancelled = orderBook.cancelOrder(ticker, orderId);
                String message = cancelled ? "Order cancelled" : "Order not found";
                
                sendResponse(exchange, 200, "{\"status\":\"success\",\"message\":\"" + message + "\"}");
            } catch (Exception e) {
                sendResponse(exchange, 400, "{\"status\":\"error\",\"message\":\"" + e.getMessage() + "\"}");
            }
        }
        
        private void handleOrderBookDepth(HttpExchange exchange) throws IOException {
            try {
                String query = exchange.getRequestURI().getQuery();
                Map<String, String> params = parseQuery(query);
                String ticker = params.get("ticker");
                
                if (ticker != null) {
                    orderBook.printOrderBookDepth(ticker);
                }
                
                sendResponse(exchange, 200, "{\"status\":\"success\",\"message\":\"Order book depth printed to console\"}");
            } catch (Exception e) {
                sendResponse(exchange, 400, "{\"status\":\"error\",\"message\":\"" + e.getMessage() + "\"}");
            }
        }
        
        private void handleMetrics(HttpExchange exchange) throws IOException {
            metrics.printMetrics();
            sendResponse(exchange, 200, "{\"status\":\"success\",\"message\":\"Metrics printed to console\"}");
        }
        
        private Map<String, String> parseQuery(String query) {
            Map<String, String> params = new HashMap<>();
            if (query != null) {
                for (String param : query.split("&")) {
                    String[] pair = param.split("=");
                    if (pair.length == 2) {
                        params.put(pair[0], pair[1]);
                    }
                }
            }
            return params;
        }
        
        private void sendResponse(HttpExchange exchange, int statusCode, String response) throws IOException {
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(statusCode, response.length());
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(response.getBytes());
            }
        }
        
        void stopServer() {
            if (server != null) {
                server.stop(0);
                logger.info("Trading API server stopped");
            }
        }
    }

    static class EnhancedSimulator implements Runnable {
        private final OrderBook book;
        private final int orderCount;
        private final String name;

        EnhancedSimulator(OrderBook book, int orderCount, String name) {
            this.book = book;
            this.orderCount = orderCount;
            this.name = name;
        }

        @Override
        public void run() {
            logger.info("Starting simulator: " + name);
            String[] stocks = marketDataFeed.getAllTickers();
            
            for (int i = 0; i < orderCount; i++) {
                OrderType type = rand.nextBoolean() ? OrderType.BUY : OrderType.SELL;
                String ticker = stocks[rand.nextInt(stocks.length)];
                int quantity = rand.nextInt(100) + 1;
                
                // Use market data for more realistic pricing
                double marketPrice = marketDataFeed.getCurrentPrice(ticker);
                double priceVariation = (rand.nextDouble() - 0.5) * 0.1 * marketPrice;
                double price = Math.max(1.0, marketPrice + priceVariation);
                
                // Random priority distribution
                Priority priority = Priority.values()[rand.nextInt(Priority.values().length)];

                book.addOrder(type, ticker, quantity, price, priority);
                book.matchOrders(ticker);
                
                // Occasionally cancel orders to test cancellation
                if (rand.nextDouble() < 0.05) { // 5% chance
                    long orderId = orderIdGenerator.get() - rand.nextInt(10) - 1;
                    book.cancelOrder(ticker, orderId);
                }
                
                // Small delay to make simulation more realistic
                try {
                    Thread.sleep(rand.nextInt(10));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            
            logger.info("Finished simulator: " + name);
        }
    }

    static void runEnhancedTests() {
        logger.info("Starting enhanced test suite");
        OrderBook book = new OrderBook();

        // Test priority matching
        book.addOrder(OrderType.BUY, "AAPL", 10, 150.0, Priority.LOW);
        book.addOrder(OrderType.BUY, "AAPL", 5, 150.0, Priority.HIGH);
        book.addOrder(OrderType.SELL, "AAPL", 10, 149.0, Priority.MEDIUM);
        book.matchOrders("AAPL");

        // Test order cancellation
        book.addOrder(OrderType.BUY, "GOOGL", 15, 2500.0, Priority.MEDIUM);
        long cancelOrderId = orderIdGenerator.get() - 1;
        book.cancelOrder("GOOGL", cancelOrderId);

        // Test order book depth
        book.addOrder(OrderType.BUY, "MSFT", 20, 299.0, Priority.HIGH);
        book.addOrder(OrderType.BUY, "MSFT", 15, 298.0, Priority.MEDIUM);
        book.addOrder(OrderType.SELL, "MSFT", 10, 301.0, Priority.HIGH);
        book.addOrder(OrderType.SELL, "MSFT", 25, 302.0, Priority.LOW);
        book.printOrderBookDepth("MSFT");

        logger.info("Enhanced tests completed");
    }

    public static void main(String[] args) throws InterruptedException, IOException {
        logger.info("Starting Enhanced Stock Trading Engine");
        OrderBook book = new OrderBook();
        TradingAPI api = new TradingAPI(book);

        // Start the REST API server
        api.startServer();

        logger.info("Running enhanced tests:");
        runEnhancedTests();

        logger.info("Starting enhanced simulation with market data:");
        Thread[] threads = new Thread[4];
        for (int i = 0; i < threads.length; i++) {
            threads[i] = new Thread(new EnhancedSimulator(book, 100, "Trader-" + (i + 1)));
            threads[i].start();
        }

        for (Thread t : threads) {
            t.join();
        }

        // Print final metrics and order book depths
        metrics.printMetrics();
        
        System.out.println("\nFinal Order Book States:");
        for (String ticker : marketDataFeed.getAllTickers()) {
            book.printOrderBookDepth(ticker);
        }

        logger.info("Enhanced Stock Trading Engine completed");
        
        // Keep server running for a bit to allow API testing
        System.out.println("\nREST API is running on http://localhost:8080");
        System.out.println("Example API calls:");
        System.out.println("- Add order: POST /api/orders?type=BUY&ticker=AAPL&quantity=10&price=150.0&priority=HIGH");
        System.out.println("- Cancel order: DELETE /api/orders/cancel?ticker=AAPL&orderId=123");
        System.out.println("- View depth: GET /api/depth?ticker=AAPL");
        System.out.println("- View metrics: GET /api/metrics");
        
        Thread.sleep(30000); // Keep running for 30 seconds
        api.stopServer();
    }
}
