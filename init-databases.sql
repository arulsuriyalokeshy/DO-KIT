-- Initialize separate databases for each microservice (database-per-service pattern)
-- This script runs automatically when the PostgreSQL container starts for the first time.

CREATE DATABASE auth_db;
CREATE DATABASE metadata_db;
CREATE DATABASE notification_db;

