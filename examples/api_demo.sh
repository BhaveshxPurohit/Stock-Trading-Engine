#!/bin/bash

# Stock Trading Engine API Demo
# Make sure the StockTradingEngine is running before executing this script

echo "Stock Trading Engine API Demo"
echo "=============================="

# Wait for server to start
echo "Waiting for server to start..."
sleep 2

# Add some orders with different priorities
echo -e "\n1. Adding high priority buy order for AAPL..."
curl -X POST "http://localhost:8080/api/orders?type=BUY&ticker=AAPL&quantity=100&price=150.50&priority=HIGH"

echo -e "\n\n2. Adding medium priority sell order for AAPL..."
curl -X POST "http://localhost:8080/api/orders?type=SELL&ticker=AAPL&quantity=50&price=149.75&priority=MEDIUM"

echo -e "\n\n3. Adding low priority buy order for GOOGL..."
curl -X POST "http://localhost:8080/api/orders?type=BUY&ticker=GOOGL&quantity=25&price=2450.00&priority=LOW"

echo -e "\n\n4. Viewing order book depth for AAPL..."
curl -X GET "http://localhost:8080/api/depth?ticker=AAPL"

echo -e "\n\n5. Viewing order book depth for GOOGL..."
curl -X GET "http://localhost:8080/api/depth?ticker=GOOGL"

echo -e "\n\n6. Cancelling an order (order ID 2)..."
curl -X DELETE "http://localhost:8080/api/orders/cancel?ticker=AAPL&orderId=2"

echo -e "\n\n7. Viewing trading metrics..."
curl -X GET "http://localhost:8080/api/metrics"

echo -e "\n\n8. Adding more orders to trigger matching..."
curl -X POST "http://localhost:8080/api/orders?type=SELL&ticker=AAPL&quantity=75&price=150.00&priority=HIGH"

echo -e "\n\nDemo completed! Check the console output of the StockTradingEngine for detailed logs." 