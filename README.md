# Auction System - Spring Boot Backend

## Requirements
- Java 17+
- Maven 3.8+
- PostgreSQL (local or Neon cloud)
- IntelliJ IDEA (recommended)

---

## Quick Start in IntelliJ IDEA

1. **Open Project**
   - File → Open → select this `backend/` folder
   - IntelliJ will detect the `pom.xml` automatically

2. **Configure Database**
   - Edit `src/main/resources/application.properties`
   - Set your PostgreSQL connection:
     ```
     spring.datasource.url=jdbc:postgresql://localhost:5432/auctiondb
     spring.datasource.username=postgres
     spring.datasource.password=yourpassword
     ```
   - For Neon: `jdbc:postgresql://your-neon-host/db?sslmode=require`

3. **Create Database**
   ```sql
   CREATE DATABASE auctiondb;
   ```
   (Hibernate will auto-create tables via `ddl-auto=update`)

4. **Run the Application**
   - Open `AuctionSystemApplication.java`
   - Click the green ▶ Run button
   - OR right-click → Run 'AuctionSystemApplication'
   - Server starts on http://localhost:8080

---

## API Endpoints

### Auth
| Method | URL | Body |
|--------|-----|------|
| POST | /api/auth/register | `{name, email, password, role}` |
| POST | /api/auth/login | `{email, password}` |
| GET | /api/auth/me | (Auth header required) |

### Auctions
| Method | URL | Auth |
|--------|-----|------|
| GET | /api/auctions | No |
| GET | /api/auctions/{id} | No |
| POST | /api/auctions | Yes |

### Bids
| Method | URL | Auth |
|--------|-----|------|
| POST | /api/auctions/{id}/bids | Yes |
| GET | /api/auctions/{id}/bids | No |
| POST | /api/auctions/{id}/auto-bid | Yes |
| DELETE | /api/auctions/{id}/auto-bid | Yes |

### Payments
| Method | URL | Auth |
|--------|-----|------|
| POST | /api/payments/process | Yes |

### WebSocket
- Connect to: `ws://localhost:8080/ws` (SockJS)
- Subscribe to: `/topic/auction/{auctionId}`

---

## Environment Variables (for Render deployment)

```
DATABASE_URL=jdbc:postgresql://host/db?sslmode=require
DB_USERNAME=user
DB_PASSWORD=pass
JWT_SECRET=your-secret-key-min-32-chars
CORS_ALLOWED_ORIGINS=https://your-frontend.vercel.app
PORT=8080
```

---

## Test Users (create via /api/auth/register)

```json
// Seller
{ "name": "Alice Seller", "email": "alice@test.com", "password": "password123", "role": "SELLER" }

// Buyer 1
{ "name": "Bob Buyer", "email": "bob@test.com", "password": "password123", "role": "BUYER" }

// Buyer 2
{ "name": "Charlie", "email": "charlie@test.com", "password": "password123", "role": "BUYER" }
```
