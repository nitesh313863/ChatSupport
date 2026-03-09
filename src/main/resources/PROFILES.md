# Spring Profiles Configuration

This project uses Spring profiles to manage different environment configurations.

## Available Profiles

| Profile | Cache TTL | Max Pages | DB DDL | SQL Log | Log Level | Hikari Pool |
|---------|-----------|-----------|--------|---------|-----------|-------------|
| `dev` | 30 min | 5 | update | ✅ | DEBUG | Default |
| `staging` | 15 min | 10 | validate | ❌ | INFO+DEBUG | Default |
| `prod` | 5 min | 20 | validate | ❌ | WARN+INFO | Optimized |

## Profile Comparison

### Development (`dev`)
- ✅ Verbose SQL logging for debugging
- ✅ Longer cache (30 min) - less DB queries during testing
- ✅ DEBUG logging for all components
- ✅ Swagger UI enabled
- ✅ Actuator endpoints fully exposed
- ❌ Not optimized for performance

### Staging (`staging`)
- ✅ Production-like configuration
- ✅ Medium cache (15 min)
- ✅ DEBUG logging for app code
- ✅ DB schema validation (no auto-update)
- ❌ No SQL logging

### Production (`prod`)
- ✅ Short cache (5 min) - fresh data
- ✅ Optimized HikariCP pool (max=20, min=5)
- ✅ WARN+INFO logging (less noise)
- ✅ DB schema validation only
- ✅ Secured actuator endpoints
- ✅ Maximum performance settings


## How to Activate Profile

### Method 1: application.properties (Default)
```properties
spring.profiles.active=dev
```

### Method 2: Command Line (Recommended for Production)
```bash
# Development
java -jar target/ChatSupport.jar --spring.profiles.active=dev

# Staging
java -jar target/ChatSupport.jar --spring.profiles.active=staging

# Production
java -jar target/ChatSupport.jar --spring.profiles.active=prod
```

### Method 3: Environment Variable
```bash
# Linux/Mac
export SPRING_PROFILES_ACTIVE=prod
java -jar target/ChatSupport.jar

# Windows
set SPRING_PROFILES_ACTIVE=prod
java -jar target/ChatSupport.jar
```

### Method 4: Docker
```bash
docker run -e SPRING_PROFILES_ACTIVE=prod myapp/chat-support:latest
```

### Method 5: Maven Run
```bash
# Development
mvn spring-boot:run -Dspring-boot.run.profiles=dev

# Staging
mvn spring-boot:run -Dspring-boot.run.profiles=staging

# Production
mvn spring-boot:run -Dspring-boot.run.profiles=prod
```

## Configuration Properties

### Custom Cache Properties
```properties
# Message cache TTL in minutes
chat.cache.ttl.minutes=10

# Maximum cached pages per room
chat.cache.max-pages-per-room=10
```

## Profile-Specific Files

```
src/main/resources/
├── application.properties          # Base configuration + active profile
├── application-dev.properties      # Development settings
├── application-staging.properties  # Staging/QA settings
└── application-prod.properties     # Production settings
```

## Active Profile Indicator

Check which profile is active via Actuator endpoint:
```bash
curl http://localhost:8086/manage/env | grep -A 5 "activeProfiles"
```

Or check application logs on startup:
```
The following profiles are active: dev
```

## Best Practices

1. **Development**: Use `dev` profile with verbose logging and longer cache
2. **Staging**: Use `staging` profile to test production-like behavior
3. **Production**: Always use `prod` profile with optimized settings
4. **Never commit** production secrets in property files - use environment variables

## Monitoring Cache Performance

Access cache statistics via:
```java
// Inject MessageCacheService and call:
CacheStats stats = messageCacheService.getStats(roomId);
double hitRate = stats.getHitRate();
```

Or check logs for cache hit/miss patterns:
```
[MESSAGE-CACHE-HIT] key=cache:messages:room:1:page:0:size:20:sort:ASC
[MESSAGE-CACHE-MISS] key=cache:messages:room:1:page:0:size:20:sort:ASC
```
