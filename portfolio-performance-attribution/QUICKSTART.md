# Quick Start Guide - Portfolio Performance Attribution API

## ⚡ 5-Minute Setup

### Step 1: Prerequisites Check
```bash
java -version          # Java 17+ required
mvn -version          # Maven 3.8+ required
```

### Step 2: SQL Server Setup
Ensure SQL Server 2019+ is running:
```sql
-- Create database
CREATE DATABASE portfolio_attribution;

-- Verify connection
SELECT @@VERSION;
```

Database will be auto-created with tables via Hibernate DDL on first run.

### Step 3: Build Project
```bash
cd portfolio-performance-attribution
mvn clean install
```

### Step 4: Start Application
```bash
mvn spring-boot:run
```

Expected output:
```
Started PortfolioPerformanceAttributionApplication in X.XXX seconds
```

### Step 5: Test Health Endpoint
```bash
curl http://localhost:8082/api/performance/health
```

Response:
```
Portfolio Performance Attribution Service is UP
```

---

## 📬 Sample API Request/Response

### Request: POST /api/performance/attribution
```bash
curl -X POST http://localhost:8082/api/performance/attribution \
  -H "Content-Type: application/json" \
  -d '{
    "requestId": "ATTR-2001",
    "portfolioId": "PF-2201",
    "valuationDate": "2026-06-14",
    "groups": [
      {
        "groupName": "Equity",
        "weightPct": 60,
        "returnPct": 1.5,
        "fallbackReturnPct": null
      },
      {
        "groupName": "FixedIncome",
        "weightPct": 30,
        "returnPct": 0.4,
        "fallbackReturnPct": null
      },
      {
        "groupName": "Cash",
        "weightPct": 10,
        "returnPct": null,
        "fallbackReturnPct": 0.05
      }
    ],
    "currency": "USD",
    "requestedBy": "advisor02"
  }'
```

### Response (200 OK)
```json
{
  "requestId": "ATTR-2001",
  "portfolioId": "PF-2201",
  "valuationDate": "2026-06-14",
  "totalContributionPct": 1.035,
  "groupContributions": [
    {
      "groupName": "Equity",
      "contributionPct": 0.9,
      "pricingMode": "PRIMARY"
    },
    {
      "groupName": "FixedIncome",
      "contributionPct": 0.12,
      "pricingMode": "PRIMARY"
    },
    {
      "groupName": "Cash",
      "contributionPct": 0.005,
      "pricingMode": "FALLBACK_USED"
    }
  ],
  "status": "DEGRADED",
  "degraded": true,
  "warnings": [
    "Fallback pricing used for Cash"
  ],
  "processedAt": "2026-06-14T10:30:00Z"
}
```

---

## 🧪 Run Tests

### All Tests (requires SQL Server)
```bash
mvn test
```

### Single Test
```bash
mvn test -Dtest=AttributionServiceIntegrationTest#testValidRequestWithPrimaryPricing
```

### Test Report
```bash
mvn test
cat target/surefire-reports/com.portfolio.performance.attribution.service.AttributionServiceIntegrationTest.txt
```

---

## 📊 Database Queries

### View All Attribution Results
```sql
USE portfolio_attribution;
SELECT * FROM attribution_results ORDER BY created_at DESC;
```

### Find Result by Request ID
```sql
SELECT * FROM attribution_results 
WHERE request_id = 'ATTR-2001';
```

### Check Idempotency (same requestId)
```sql
SELECT request_id, COUNT(*) as count 
FROM attribution_results 
GROUP BY request_id 
HAVING COUNT(*) > 1;
```

---

## 🔍 Logging & Debugging

### View Logs with Request ID
```bash
# In application log output, look for lines like:
# 2026-06-28 10:30:00 INFO  [...] Processing attribution request: requestId=ATTR-2001, ...
# 2026-06-28 10:30:00 DEBUG [...] Calculated contribution for Equity: 0.9 (weight=60, return=1.5, mode=PRIMARY)
```

### Enable Debug Logging
Update `application.properties`:
```properties
logging.level.com.portfolio.performance.attribution=DEBUG
logging.level.org.hibernate.SQL=DEBUG
```

---

## 🚨 Common Issues & Solutions

| Issue | Cause | Solution |
|-------|-------|----------|
| Connection refused | SQL Server not running | Start SQL Server service |
| Database not found | `portfolio_attribution` doesn't exist | Create database manually or let Hibernate create it |
| Total weight validation error | Weight sum outside 99-101% | Adjust group weights to total 100% ±1% |
| Table not found in tests | Wrong test profile | Ensure `application-test.properties` is being used |
| Duplicate request error | Same requestId submitted twice | Use unique requestId for each request |

---

## 📈 Performance Tips

- Single request: ~50-100ms typical
- Scales linearly with number of groups (usually 3-10 groups)
- Database connection pooling: HikariCP (default)
- Use unique requestId for concurrent requests

---

## 🔐 Security Notes

- Input validation prevents injection attacks
- All requests logged with correlation ID
- Sensitive errors don't expose internal details
- BigDecimal ensures no precision loss

---

## 📞 Useful Commands

```bash
# Build without tests
mvn clean install -DskipTests

# Run with specific profile
mvn spring-boot:run -Dspring-boot.run.arguments="--spring.profiles.active=test"

# Check dependency tree
mvn dependency:tree

# Verify code quality (if available)
mvn checkstyle:check pmd:check
```

---

## 🎓 Next Steps

1. Review `ARCHITECTURE.md` for detailed design decisions
2. Review `src/main/java/.../service/AttributionService.java` for workflow
3. Review test file: `src/test/java/.../AttributionServiceIntegrationTest.java`
4. Customize error responses in `AttributionController.java`
5. Add Spring Security for production environments

---

## 📖 Related Documents

- `README.md` - Full feature overview
- `ARCHITECTURE.md` - Design patterns and assumptions  
- `pom.xml` - Dependency management
- `application.properties` - Configuration

---

Created: June 28, 2026  
Version: 1.0.0

