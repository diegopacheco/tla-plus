INSERT INTO product (id, price) VALUES (1, 100), (2, 200) ON CONFLICT (id) DO NOTHING;
