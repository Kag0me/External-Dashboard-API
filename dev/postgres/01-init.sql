\getenv app_password APP_PASSWORD
CREATE EXTENSION vector;
CREATE ROLE insights LOGIN PASSWORD :'app_password';
CREATE SCHEMA app AUTHORIZATION insights;
