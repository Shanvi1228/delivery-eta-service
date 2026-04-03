INSERT INTO zones (id, name, traffic_penalty_minutes) VALUES
  (1, 'Koramangala', 5),
  (2, 'Indiranagar', 3),
  (3, 'Whitefield', 8)
ON CONFLICT (id) DO NOTHING;

INSERT INTO delivery_partners (id, name, is_available) VALUES
  ('aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa', 'Ravi', true),
  ('bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb', 'Suresh', true),
  ('cccccccc-cccc-cccc-cccc-cccccccccccc', 'Manoj', true),
  ('dddddddd-dddd-dddd-dddd-dddddddddddd', 'Ajay', true),
  ('eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee', 'Priya', true)
ON CONFLICT (id) DO NOTHING;
