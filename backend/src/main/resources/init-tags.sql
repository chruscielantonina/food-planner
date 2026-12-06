-- 1. Tag kategorii posiłku
INSERT INTO tag (id, name)
SELECT gen_random_uuid(), 'Śniadanie'
    WHERE NOT EXISTS (
    SELECT 1 FROM tag WHERE LOWER(name) = LOWER('Śniadanie')
);

-- 2. Tag cechy żywieniowej
INSERT INTO tag (id, name)
SELECT gen_random_uuid(), 'Wysokobiałkowe'
    WHERE NOT EXISTS (
    SELECT 1 FROM tag WHERE LOWER(name) = LOWER('Wysokobiałkowe')
);

-- 3. Tag alergenu / do wykluczeń
INSERT INTO tag (id, name)
SELECT gen_random_uuid(), 'Nabiał'
    WHERE NOT EXISTS (
    SELECT 1 FROM tag WHERE LOWER(name) = LOWER('Nabiał')
);