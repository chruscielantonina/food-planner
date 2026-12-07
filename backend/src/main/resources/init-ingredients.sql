-- 1. Produkt bazowy (bez marki i kodu kreskowego, z kompletem witamin)
INSERT INTO ingredient (
    id, user_id, barcode, name, name_en, brand,
    calories_100g, protein_100g, fats_100g, carbs_100g,
    vitamin_a_mcg_100g, vitamin_c_mg_100g, vitamin_d_mcg_100g, vitamin_e_mg_100g, vitamin_b12_mcg_100g,
    package_weight_g, serving_weight_g, piece_weight_g,
    verified, hidden, created_at
)
SELECT
    gen_random_uuid(),
    (SELECT id FROM users WHERE role = 'ADMIN' ORDER BY created_at ASC LIMIT 1),
    NULL, 'Jajko kurze', 'Chicken egg', NULL,
    143.0, 12.6, 9.5, 0.7,
    160.0, 0.0, 2.0, 1.05, 0.89,
    NULL, NULL, 60.0,
    true, false, NOW()
WHERE NOT EXISTS (
    SELECT 1 FROM ingredient
    WHERE name = 'Jajko kurze' AND brand IS NOT DISTINCT FROM NULL
    );

-- 2. Produkt markowy z kodem kreskowym (część witamin jako NULL)
INSERT INTO ingredient (
    id, user_id, barcode, name, name_en, brand,
    calories_100g, protein_100g, fats_100g, carbs_100g,
    vitamin_a_mcg_100g, vitamin_c_mg_100g, vitamin_d_mcg_100g, vitamin_e_mg_100g, vitamin_b12_mcg_100g,
    package_weight_g, serving_weight_g, piece_weight_g,
    verified, hidden, created_at
)
SELECT
    gen_random_uuid(),
    (SELECT id FROM users WHERE role = 'ADMIN' ORDER BY created_at ASC LIMIT 1),
    '5900512320103', 'Skyr naturalny', 'Plain skyr', 'Piątnica',
    64.0, 12.0, 0.0, 4.1,
    NULL, NULL, NULL, NULL, 0.5,
    150.0, NULL, NULL,
    true, false, NOW()
WHERE NOT EXISTS (
    SELECT 1 FROM ingredient
    WHERE name = 'Skyr naturalny' AND brand IS NOT DISTINCT FROM 'Piątnica'
    );

-- 3. Krótsza wersja (gdy pomijasz witaminy — w bazie zapiszą się jako NULL)
INSERT INTO ingredient (
    id, user_id, barcode, name, name_en, brand,
    calories_100g, protein_100g, fats_100g, carbs_100g,
    package_weight_g, serving_weight_g, piece_weight_g,
    verified, hidden, created_at
)
SELECT
    gen_random_uuid(),
    (SELECT id FROM users WHERE role = 'ADMIN' ORDER BY created_at ASC LIMIT 1),
    NULL, 'Płatki owsiane górskie', 'Rolled oats', 'Kupiec',
    366.0, 11.9, 7.2, 62.4,
    500.0, 50.0, NULL,
    true, false, NOW()
WHERE NOT EXISTS (
    SELECT 1 FROM ingredient
    WHERE name = 'Płatki owsiane górskie' AND brand IS NOT DISTINCT FROM 'Kupiec'
    );

-- Uzupełnienie miar dla rekordów, które istniały w bazie wcześniej
UPDATE ingredient
SET piece_weight_g = 60.0
WHERE name = 'Jajko kurze' AND brand IS NOT DISTINCT FROM NULL AND piece_weight_g IS NULL;

UPDATE ingredient
SET package_weight_g = 150.0
WHERE name = 'Skyr naturalny' AND brand IS NOT DISTINCT FROM 'Piątnica' AND package_weight_g IS NULL;

UPDATE ingredient
SET package_weight_g = COALESCE(package_weight_g, 500.0),
    serving_weight_g = COALESCE(serving_weight_g, 50.0)
WHERE name = 'Płatki owsiane górskie' AND brand IS NOT DISTINCT FROM 'Kupiec';