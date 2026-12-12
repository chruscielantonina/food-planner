-- 1. Meal category tag
INSERT INTO tag (id, name, name_en)
SELECT gen_random_uuid(), 'Śniadanie', 'breakfast'
    WHERE NOT EXISTS (
    SELECT 1 FROM tag WHERE LOWER(name) = LOWER('Śniadanie')
);

-- 2. Nutrition feature tag
INSERT INTO tag (id, name, name_en)
SELECT gen_random_uuid(), 'Wysokobiałkowe', 'high-protein'
    WHERE NOT EXISTS (
    SELECT 1 FROM tag WHERE LOWER(name) = LOWER('Wysokobiałkowe')
);

-- 3. Allergen / exclusion tag
INSERT INTO tag (id, name, name_en)
SELECT gen_random_uuid(), 'Nabiał', 'dairy'
    WHERE NOT EXISTS (
    SELECT 1 FROM tag WHERE LOWER(name) = LOWER('Nabiał')
);

-- Fill in English names for seed tags created before the name_en column existed
UPDATE tag SET name_en = 'breakfast' WHERE LOWER(name) = LOWER('Śniadanie') AND name_en IS NULL;
UPDATE tag SET name_en = 'high-protein' WHERE LOWER(name) = LOWER('Wysokobiałkowe') AND name_en IS NULL;
UPDATE tag SET name_en = 'dairy' WHERE LOWER(name) = LOWER('Nabiał') AND name_en IS NULL;