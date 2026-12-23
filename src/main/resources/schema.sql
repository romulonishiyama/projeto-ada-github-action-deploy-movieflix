CREATE SCHEMA IF NOT EXISTS public;
GRANT ALL PRIVILEGES ON SCHEMA public TO movieflix;
ALTER ROLE movieflix IN DATABASE movieflix SET search_path TO public;
