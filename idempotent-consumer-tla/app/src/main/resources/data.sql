INSERT INTO wallet (id, balance) VALUES (1, 0), (2, 0) ON CONFLICT (id) DO NOTHING;
