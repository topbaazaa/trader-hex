-- Replace non-UUID demo seed IDs with valid UUIDs so UUID.fromString() succeeds
UPDATE portfolio_history SET id = '00000000-0000-0000-0000-000000000001' WHERE id = 'hist-demo-0001';
UPDATE portfolio_history SET id = '00000000-0000-0000-0000-000000000002' WHERE id = 'hist-demo-0002';
UPDATE portfolio_history SET id = '00000000-0000-0000-0000-000000000003' WHERE id = 'hist-demo-0003';
UPDATE portfolio_history SET id = '00000000-0000-0000-0000-000000000004' WHERE id = 'hist-demo-0004';
