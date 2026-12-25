-- =============================================================================
-- FoodBridge Full Development & Demo Seed (PostgreSQL)
-- =============================================================================
-- Safe to run after database/schema.sql (and optionally database/seed.sql).
-- Idempotent: running this file multiple times will not duplicate rows.
--
-- Login credentials for ALL seeded accounts (PBKDF2-HMAC-SHA256, 65536 iters):
--   Password for every account below: 123456
--
--   ADMIN       : admin@gmail.com        (full admin permissions)
--   ADMIN       : admin2@gmail.com       (limited: MANAGE_EVENTS only — for testing Proxy)
--   DONOR       : donor@gmail.com        (Individual donor, Cairo - Nasr City)
--   DONOR       : orgdonor@gmail.com     (Organization donor, Cairo - Maadi)
--   VOLUNTEER   : volunteer@gmail.com    (weekends, transport, 12.5h, Participation cert eligible)
--   VOLUNTEER   : volunteer2@gmail.com   (weekdays, transport, 52.0h, Achievement cert eligible)
--   BENEFICIARY : beneficiary@gmail.com  (household 4, Cairo - Nasr City)
--   BENEFICIARY : beneficiary2@gmail.com (household 6, Giza - Dokki)
-- =============================================================================

BEGIN;

-- -----------------------------------------------------------------------------
-- 1. Lookup Tables (ensures required starter rows exist)
-- -----------------------------------------------------------------------------
INSERT INTO event_types(name) VALUES
  ('Fundraising'),
  ('Workshop'),
  ('Food Distribution')
ON CONFLICT (name) DO NOTHING;

INSERT INTO food_categories(name) VALUES
  ('Cooked meals'),
  ('Bakery'),
  ('Dairy'),
  ('Canned'),
  ('Produce')
ON CONFLICT (name) DO NOTHING;

INSERT INTO units(name) VALUES
  ('kg'),
  ('meals'),
  ('boxes'),
  ('liters')
ON CONFLICT (name) DO NOTHING;

INSERT INTO donation_statuses(name) VALUES
  ('Posted'),
  ('Paid'),
  ('Picked up'),
  ('Delivered'),
  ('Expired'),
  ('Cancelled')
ON CONFLICT (name) DO NOTHING;

INSERT INTO areas(city, district) VALUES
  ('Cairo', 'Nasr City'),
  ('Cairo', 'Maadi'),
  ('Giza', 'Dokki'),
  ('Alexandria', 'Smouha')
ON CONFLICT (city, district) DO NOTHING;

-- -----------------------------------------------------------------------------
-- 2. Users & Role Subtypes (password for all = '123456')
-- -----------------------------------------------------------------------------
DO $$
DECLARE
  -- Areas
  v_area_nasr   BIGINT := (SELECT id FROM areas WHERE city = 'Cairo' AND district = 'Nasr City');
  v_area_maadi  BIGINT := (SELECT id FROM areas WHERE city = 'Cairo' AND district = 'Maadi');
  v_area_dokki  BIGINT := (SELECT id FROM areas WHERE city = 'Giza'  AND district = 'Dokki');

  -- Lookups
  v_st_posted    BIGINT := (SELECT id FROM donation_statuses WHERE name = 'Posted');
  v_st_paid      BIGINT := (SELECT id FROM donation_statuses WHERE name = 'Paid');
  v_st_delivered BIGINT := (SELECT id FROM donation_statuses WHERE name = 'Delivered');

  v_cat_meals    BIGINT := (SELECT id FROM food_categories WHERE name = 'Cooked meals');
  v_cat_bakery   BIGINT := (SELECT id FROM food_categories WHERE name = 'Bakery');
  v_cat_dairy    BIGINT := (SELECT id FROM food_categories WHERE name = 'Dairy');
  v_cat_canned   BIGINT := (SELECT id FROM food_categories WHERE name = 'Canned');
  v_cat_produce  BIGINT := (SELECT id FROM food_categories WHERE name = 'Produce');

  v_unit_kg      BIGINT := (SELECT id FROM units WHERE name = 'kg');
  v_unit_meals   BIGINT := (SELECT id FROM units WHERE name = 'meals');
  v_unit_boxes   BIGINT := (SELECT id FROM units WHERE name = 'boxes');
  v_unit_liters  BIGINT := (SELECT id FROM units WHERE name = 'liters');

  v_et_dist      BIGINT := (SELECT id FROM event_types WHERE name = 'Food Distribution');
  v_et_workshop  BIGINT := (SELECT id FROM event_types WHERE name = 'Workshop');
  v_et_fund      BIGINT := (SELECT id FROM event_types WHERE name = 'Fundraising');

  -- Users
  v_admin1       BIGINT;
  v_admin2       BIGINT;
  v_donor1       BIGINT;
  v_donor2       BIGINT;
  v_vol1         BIGINT;
  v_vol2         BIGINT;
  v_ben1         BIGINT;
  v_ben2         BIGINT;

  -- Operational IDs
  v_don_money1   BIGINT;
  v_don_money2   BIGINT;
  v_don_money3   BIGINT;
  v_don_food1    BIGINT;
  v_don_food2    BIGINT;
  v_don_food3    BIGINT;
  v_task_deliv   BIGINT;
  v_ev1          BIGINT;
  v_ev2          BIGINT;
  v_ev3          BIGINT;
BEGIN
  -- ---- Admins ----
  INSERT INTO users(name, email, password_hash, phone, address, area_id, role, is_active)
  VALUES (
    'System Admin',
    'admin@gmail.com',
    '65536:ZqdvdBNwiM6W1ex92asrKg==:Pc6xqTZuoeJKmqGTvP2QErXPnjvdbQXrSdSfcXPbfjA=',
    '01000000001', 'Main Office, Nasr City, Cairo', v_area_nasr, 'ADMIN', TRUE
  ) ON CONFLICT (email) DO NOTHING;
  SELECT id INTO v_admin1 FROM users WHERE email = 'admin@gmail.com';
  INSERT INTO admins(user_id) VALUES (v_admin1) ON CONFLICT DO NOTHING;

  INSERT INTO admin_permissions(admin_id, permission)
  SELECT v_admin1, unnest(ARRAY[
    'MANAGE_USERS',
    'MANAGE_EVENTS',
    'MANAGE_DONATIONS',
    'MANAGE_BENEFICIARIES',
    'MANAGE_VOLUNTEERS',
    'MANAGE_LOOKUPS',
    'VIEW_REPORTS',
    'SEND_BROADCASTS',
    'MANAGE_PERMISSIONS'
  ])
  ON CONFLICT DO NOTHING;

  INSERT INTO users(name, email, password_hash, phone, address, area_id, role, is_active)
  VALUES (
    'Events Coordinator Admin',
    'admin2@gmail.com',
    '65536:U8xROs7V2g0VxTIvitxrCg==:b7wfKmK+xTqhE1c7lk/WxY1nCqToo75CKmuA8+m24fY=',
    '01000000011', 'Branch Office, Maadi, Cairo', v_area_maadi, 'ADMIN', TRUE
  ) ON CONFLICT (email) DO NOTHING;
  SELECT id INTO v_admin2 FROM users WHERE email = 'admin2@gmail.com';
  INSERT INTO admins(user_id) VALUES (v_admin2) ON CONFLICT DO NOTHING;
  INSERT INTO admin_permissions(admin_id, permission)
  VALUES (v_admin2, 'MANAGE_EVENTS')
  ON CONFLICT DO NOTHING;

  -- ---- Donors ----
  INSERT INTO users(name, email, password_hash, phone, address, area_id, role, is_active)
  VALUES (
    'Demo Donor',
    'donor@gmail.com',
    '65536:mXZOBVpHQzTJ1QkcnMUn7w==:ik7oPpseK+Upw3GJ7vh2XV4yHuYc+LTrW6cGsem7cZU=',
    '01000000002', '12 Abbas El Akkad, Nasr City', v_area_nasr, 'DONOR', TRUE
  ) ON CONFLICT (email) DO NOTHING;
  SELECT id INTO v_donor1 FROM users WHERE email = 'donor@gmail.com';
  INSERT INTO donors(user_id, donor_type, organization_name)
  VALUES (v_donor1, 'Individual', NULL)
  ON CONFLICT (user_id) DO NOTHING;

  INSERT INTO users(name, email, password_hash, phone, address, area_id, role, is_active)
  VALUES (
    'Nile Bakery Group',
    'orgdonor@gmail.com',
    '65536:8Z//5aX2rZycKyI+4meBpw==:o+k3XqYzQqxRTzcbqp/aPu+wJMWb+eVavHK07mlhHDY=',
    '01000000012', 'Road 9, Maadi, Cairo', v_area_maadi, 'DONOR', TRUE
  ) ON CONFLICT (email) DO NOTHING;
  SELECT id INTO v_donor2 FROM users WHERE email = 'orgdonor@gmail.com';
  INSERT INTO donors(user_id, donor_type, organization_name)
  VALUES (v_donor2, 'Organization', 'Nile Bakery Group')
  ON CONFLICT (user_id) DO NOTHING;

  -- ---- Volunteers ----
  INSERT INTO users(name, email, password_hash, phone, address, area_id, role, is_active)
  VALUES (
    'Demo Volunteer',
    'volunteer@gmail.com',
    '65536:s7mVmLgqzuSyI1EbPWFaAg==:gcKH6SZj82XN9SMrknvKUAZ9Bve5wM8dD9ChIIF3MT4=',
    '01000000003', '45 Degla St, Maadi, Cairo', v_area_maadi, 'VOLUNTEER', TRUE
  ) ON CONFLICT (email) DO NOTHING;
  SELECT id INTO v_vol1 FROM users WHERE email = 'volunteer@gmail.com';
  INSERT INTO volunteers(user_id, availability, has_transport, total_hours)
  VALUES (v_vol1, 'weekends', TRUE, 12.5)
  ON CONFLICT (user_id) DO NOTHING;

  INSERT INTO volunteer_skills(volunteer_id, skill)
  SELECT v_vol1, unnest(ARRAY['Driving', 'First aid', 'Logistics'])
  ON CONFLICT DO NOTHING;
  INSERT INTO volunteer_preferences(volunteer_id, preference)
  SELECT v_vol1, unnest(ARRAY['Pickup', 'Food Distribution'])
  ON CONFLICT DO NOTHING;

  INSERT INTO users(name, email, password_hash, phone, address, area_id, role, is_active)
  VALUES (
    'Sara Volunteer',
    'volunteer2@gmail.com',
    '65536:vE29IfJkmGYsTp+w0ve0rg==:b8GoSYK+8IYfHA3n6fsmedH+eg1UANfd47RUdA7fWEQ=',
    '01000000013', '18 Tahrir St, Dokki, Giza', v_area_dokki, 'VOLUNTEER', TRUE
  ) ON CONFLICT (email) DO NOTHING;
  SELECT id INTO v_vol2 FROM users WHERE email = 'volunteer2@gmail.com';
  INSERT INTO volunteers(user_id, availability, has_transport, total_hours)
  VALUES (v_vol2, 'weekdays', TRUE, 52.0)
  ON CONFLICT (user_id) DO NOTHING;

  INSERT INTO volunteer_skills(volunteer_id, skill)
  SELECT v_vol2, unnest(ARRAY['Logistics', 'Packing', 'Driving'])
  ON CONFLICT DO NOTHING;
  INSERT INTO volunteer_preferences(volunteer_id, preference)
  SELECT v_vol2, unnest(ARRAY['Workshop', 'Food Distribution', 'Pickup'])
  ON CONFLICT DO NOTHING;

  -- ---- Beneficiaries ----
  INSERT INTO users(name, email, password_hash, phone, address, area_id, role, is_active)
  VALUES (
    'Demo Beneficiary',
    'beneficiary@gmail.com',
    '65536:h4P+D+34NLYo4Ezyh6kwZw==:GS61r2qXdVpjYpaZlj3yP9hB6cDEtQttIb2QsqopdLM=',
    '01000000004', 'Block 7, Nasr City, Cairo', v_area_nasr, 'BENEFICIARY', TRUE
  ) ON CONFLICT (email) DO NOTHING;
  SELECT id INTO v_ben1 FROM users WHERE email = 'beneficiary@gmail.com';
  INSERT INTO beneficiaries(user_id, household_size, needs)
  VALUES (v_ben1, 4, 'Dry food, canned beans, and bakery items')
  ON CONFLICT (user_id) DO NOTHING;

  INSERT INTO users(name, email, password_hash, phone, address, area_id, role, is_active)
  VALUES (
    'Giza Family Household',
    'beneficiary2@gmail.com',
    '65536:WlERvFsq9HNMnCPjSzz8mw==:s9PO1x7SpW0Vd6lYu+wMMn3iEFtmU/GdKUA3HTcqxv0=',
    '01000000014', '22 Mesaha Sq, Dokki, Giza', v_area_dokki, 'BENEFICIARY', TRUE
  ) ON CONFLICT (email) DO NOTHING;
  SELECT id INTO v_ben2 FROM users WHERE email = 'beneficiary2@gmail.com';
  INSERT INTO beneficiaries(user_id, household_size, needs)
  VALUES (v_ben2, 6, 'Cooked meals and dairy for children')
  ON CONFLICT (user_id) DO NOTHING;

  -- ---------------------------------------------------------------------------
  -- 3. Money & Food Donations + Receipts + Pickup Tasks + Distributions
  --    (Guarded by receipt_number / seed marker so re-runs stay idempotent)
  -- ---------------------------------------------------------------------------
  IF NOT EXISTS (SELECT 1 FROM receipts WHERE receipt_number = 'FB-SEED-0001') THEN
    -- Money Donation #1: Paid online + Receipt
    INSERT INTO donations(donor_id, area_id, donation_date, status_id, donation_type)
    VALUES (v_donor1, v_area_nasr, CURRENT_DATE - 3, v_st_paid, 'MONEY')
    RETURNING id INTO v_don_money1;

    INSERT INTO money_donations(donation_id, amount, method, transaction_id, paid)
    VALUES (v_don_money1, 1500.00, 'online', 'ONL-SEED0001', TRUE);

    INSERT INTO receipts(donation_id, receipt_number, issue_date)
    VALUES (v_don_money1, 'FB-SEED-0001', CURRENT_DATE - 3);

    -- Money Donation #2: Posted unpaid cash (ready to test Pay / Cancel)
    INSERT INTO donations(donor_id, area_id, donation_date, status_id, donation_type)
    VALUES (v_donor1, v_area_nasr, CURRENT_DATE, v_st_posted, 'MONEY')
    RETURNING id INTO v_don_money2;

    INSERT INTO money_donations(donation_id, amount, method, transaction_id, paid)
    VALUES (v_don_money2, 500.00, 'cash', NULL, FALSE);

    -- Money Donation #3: Posted unpaid check from organization donor
    INSERT INTO donations(donor_id, area_id, donation_date, status_id, donation_type)
    VALUES (v_donor2, v_area_maadi, CURRENT_DATE - 1, v_st_posted, 'MONEY')
    RETURNING id INTO v_don_money3;

    INSERT INTO money_donations(donation_id, amount, method, transaction_id, paid)
    VALUES (v_don_money3, 2500.00, 'check', NULL, FALSE);

    -- Food Donation #1: Posted -> PENDING PickupTask (open for volunteers to accept)
    INSERT INTO donations(donor_id, area_id, donation_date, status_id, donation_type)
    VALUES (v_donor1, v_area_nasr, CURRENT_DATE, v_st_posted, 'FOOD')
    RETURNING id INTO v_don_food1;

    INSERT INTO food_donations(donation_id, expiry_date, pickup_window)
    VALUES (v_don_food1, CURRENT_DATE + 10, 'weekends 10:00-14:00');

    INSERT INTO food_items(food_donation_id, name, quantity, category_id, unit_id, allergens, expiry_date) VALUES
      (v_don_food1, 'Canned Beans', 20, v_cat_canned, v_unit_boxes, NULL, CURRENT_DATE + 90),
      (v_don_food1, 'Fresh Apples', 12, v_cat_produce, v_unit_kg, NULL, CURRENT_DATE + 7);

    INSERT INTO pickup_tasks(food_donation_id, volunteer_id, beneficiary_id, status, required_skill)
    VALUES (v_don_food1, NULL, v_ben1, 'PENDING', 'Driving');

    -- Food Donation #2: Posted -> ASSIGNED PickupTask (ready to mark Picked Up / Declined)
    INSERT INTO donations(donor_id, area_id, donation_date, status_id, donation_type)
    VALUES (v_donor2, v_area_maadi, CURRENT_DATE, v_st_posted, 'FOOD')
    RETURNING id INTO v_don_food2;

    INSERT INTO food_donations(donation_id, expiry_date, pickup_window)
    VALUES (v_don_food2, CURRENT_DATE + 2, 'weekdays 09:00-12:00');

    INSERT INTO food_items(food_donation_id, name, quantity, category_id, unit_id, allergens, expiry_date) VALUES
      (v_don_food2, 'Whole Wheat Bread', 30, v_cat_bakery, v_unit_boxes, 'Gluten', CURRENT_DATE + 2),
      (v_don_food2, 'Croissants', 15, v_cat_bakery, v_unit_boxes, 'Gluten, Dairy', CURRENT_DATE + 2);

    INSERT INTO pickup_tasks(food_donation_id, volunteer_id, beneficiary_id, status, required_skill)
    VALUES (v_don_food2, v_vol1, v_ben1, 'ASSIGNED', 'Logistics');

    -- Food Donation #3: Delivered -> DELIVERED PickupTask + Distribution (populates ImpactReport)
    INSERT INTO donations(donor_id, area_id, donation_date, status_id, donation_type)
    VALUES (v_donor2, v_area_dokki, CURRENT_DATE - 2, v_st_delivered, 'FOOD')
    RETURNING id INTO v_don_food3;

    INSERT INTO food_donations(donation_id, expiry_date, pickup_window)
    VALUES (v_don_food3, CURRENT_DATE + 1, 'weekdays 13:00-16:00');

    INSERT INTO food_items(food_donation_id, name, quantity, category_id, unit_id, allergens, expiry_date) VALUES
      (v_don_food3, 'Hot Chicken Meals', 40, v_cat_meals, v_unit_meals, NULL, CURRENT_DATE - 1),
      (v_don_food3, 'Fresh Milk', 10, v_cat_dairy, v_unit_liters, 'Dairy', CURRENT_DATE + 3);

    INSERT INTO pickup_tasks(
      food_donation_id, volunteer_id, beneficiary_id, pickup_time, delivery_time, status, hours_spent, required_skill
    ) VALUES (
      v_don_food3, v_vol2, v_ben2,
      NOW() - INTERVAL '2 days' - INTERVAL '2 hours',
      NOW() - INTERVAL '2 days',
      'DELIVERED', 2.0, NULL
    ) RETURNING id INTO v_task_deliv;

    INSERT INTO distributions(food_donation_id, beneficiary_id, volunteer_id, pickup_task_id, distribution_date, quantity)
    VALUES (v_don_food3, v_ben2, v_vol2, v_task_deliv, CURRENT_DATE - 2, 50);
  END IF;

  -- ---------------------------------------------------------------------------
  -- 4. Beneficiary Donation Requests
  -- ---------------------------------------------------------------------------
  IF NOT EXISTS (SELECT 1 FROM donation_requests WHERE beneficiary_id = v_ben1) THEN
    INSERT INTO donation_requests(beneficiary_id, category_id, unit_id, quantity, request_date, status) VALUES
      (v_ben1, v_cat_canned, v_unit_boxes, 5, CURRENT_DATE,     'PENDING'),
      (v_ben1, v_cat_bakery, v_unit_boxes, 3, CURRENT_DATE - 5, 'REJECTED'),
      (v_ben2, v_cat_meals,  v_unit_meals, 20, CURRENT_DATE - 2, 'APPROVED');
  END IF;

  -- ---------------------------------------------------------------------------
  -- 5. Events & Volunteer Registrations
  -- ---------------------------------------------------------------------------
  IF NOT EXISTS (SELECT 1 FROM events WHERE title = 'Nasr City Food Drive') THEN
    INSERT INTO events(title, description, event_date, location, event_type_id, required_skill, status, capacity)
    VALUES (
      'Nasr City Food Drive',
      'Pack and distribute monthly food boxes to local households',
      NOW() + INTERVAL '5 days', 'Nasr City Community Center', v_et_dist, 'Logistics', 'SCHEDULED', 25
    ) RETURNING id INTO v_ev1;

    INSERT INTO events(title, description, event_date, location, event_type_id, required_skill, status, capacity)
    VALUES (
      'Community First Aid Workshop',
      'Hands-on food safety and first aid training for volunteers',
      NOW() + INTERVAL '10 days', 'FoodBridge Main Office', v_et_workshop, 'First aid', 'SCHEDULED', 15
    ) RETURNING id INTO v_ev2;

    INSERT INTO events(title, description, event_date, location, event_type_id, required_skill, status, capacity)
    VALUES (
      'Annual Charity Gala',
      'Fundraiser supporting winter food security programs',
      NOW() + INTERVAL '20 days', 'Cairo Nile Hall', v_et_fund, NULL, 'SCHEDULED', NULL
    ) RETURNING id INTO v_ev3;

    INSERT INTO events(title, description, event_date, location, event_type_id, required_skill, status, capacity)
    VALUES (
      'Winter Outreach (Cancelled)',
      'Postponed due to venue maintenance',
      NOW() + INTERVAL '12 days', 'Dokki Youth Club', v_et_dist, NULL, 'CANCELLED', 30
    );

    INSERT INTO event_registrations(event_id, volunteer_id, attendance_status, ticket_code) VALUES
      (v_ev1, v_vol1, 'REGISTERED', 'TKT-E' || v_ev1 || '-V' || v_vol1 || '-0001'),
      (v_ev1, v_vol2, 'REGISTERED', 'TKT-E' || v_ev1 || '-V' || v_vol2 || '-0002'),
      (v_ev2, v_vol1, 'ATTENDED',   'TKT-E' || v_ev2 || '-V' || v_vol1 || '-0003')
    ON CONFLICT (event_id, volunteer_id) DO NOTHING;
  END IF;

  -- ---------------------------------------------------------------------------
  -- 6. Volunteer Hours & Certificates
  -- ---------------------------------------------------------------------------
  IF NOT EXISTS (SELECT 1 FROM volunteer_hours WHERE volunteer_id = v_vol1) THEN
    INSERT INTO volunteer_hours(volunteer_id, hours, source, note) VALUES
      (v_vol1, 4.5,  'PICKUP', 'Bakery pickup and Nasr City delivery'),
      (v_vol1, 5.0,  'EVENT',  'Community First Aid Workshop'),
      (v_vol1, 3.0,  'MANUAL', 'Warehouse inventory sorting'),
      (v_vol2, 22.0, 'PICKUP', 'Giza weekly food deliveries'),
      (v_vol2, 20.0, 'EVENT',  'Ramadan & seasonal distribution drives'),
      (v_vol2, 10.0, 'MANUAL', 'New volunteer onboarding');
  END IF;

  INSERT INTO certificates(volunteer_id, certificate_number, certificate_type, hours_at_issue)
  VALUES (v_vol1, 'CERT-SEED-0001', 'PARTICIPATION', 12.5)
  ON CONFLICT (certificate_number) DO NOTHING;

  -- ---------------------------------------------------------------------------
  -- 7. Starter Notifications
  -- ---------------------------------------------------------------------------
  IF NOT EXISTS (SELECT 1 FROM notifications WHERE recipient_user_id = v_vol1) THEN
    INSERT INTO notifications(recipient_user_id, message, status) VALUES
      (v_vol1,   'You were assigned a pickup task in Maadi (Whole Wheat Bread & Croissants).', 'PENDING'),
      (v_vol1,   'Welcome to FoodBridge! Complete 10 hours to unlock your Participation Certificate.', 'READ'),
      (v_donor1, 'Thank you! Your online donation (ref ONL-SEED0001) has been received.', 'PENDING'),
      (v_ben2,   'Your food request for Cooked meals has been APPROVED.', 'PENDING'),
      (v_admin1, 'FoodBridge demo seed loaded successfully.', 'READ');
  END IF;
END $$;

COMMIT;
