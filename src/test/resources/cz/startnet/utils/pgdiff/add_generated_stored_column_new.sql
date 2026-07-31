--
-- PostgreSQL database dump
--

SET statement_timeout = 0;
SET lock_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SELECT pg_catalog.set_config('search_path', '', false);
SET check_function_bodies = false;

SET default_tablespace = '';
SET default_table_access_method = heap;

--
-- Name: products; Type: TABLE; Schema: public; Owner: postgres
--

CREATE TABLE public.products (
    id integer NOT NULL,
    price numeric NOT NULL,
    tax_rate numeric NOT NULL,
    price_with_tax numeric GENERATED ALWAYS AS (price * (1 + tax_rate)) STORED NOT NULL
);

ALTER TABLE public.products OWNER TO postgres;

--
-- PostgreSQL database dump complete
--
