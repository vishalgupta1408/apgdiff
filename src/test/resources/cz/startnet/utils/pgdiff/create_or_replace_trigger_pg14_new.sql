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
-- Name: orders; Type: TABLE; Schema: public; Owner: postgres
--

CREATE TABLE public.orders (
    id integer NOT NULL,
    total numeric
);

ALTER TABLE public.orders OWNER TO postgres;

--
-- Name: fn_audit(); Type: FUNCTION; Schema: public; Owner: postgres
--

CREATE FUNCTION public.fn_audit() RETURNS trigger
    LANGUAGE plpgsql
    AS $$BEGIN RETURN NEW; END;$$;

ALTER FUNCTION public.fn_audit() OWNER TO postgres;

--
-- Name: orders trg_audit; Type: TRIGGER; Schema: public; Owner: postgres
-- PG 14+: CREATE OR REPLACE TRIGGER syntax
--

CREATE OR REPLACE TRIGGER trg_audit
    AFTER INSERT OR UPDATE ON public.orders
    FOR EACH ROW EXECUTE FUNCTION public.fn_audit();

--
-- PostgreSQL database dump complete
--
