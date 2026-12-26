-- Track product acquisition cost for admin profit reporting.
ALTER TABLE public.products
ADD COLUMN IF NOT EXISTS purchase_price numeric(12,2) NOT NULL DEFAULT 0;
