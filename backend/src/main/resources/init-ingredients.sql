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
    v.*,
    true, false, NOW()
FROM (VALUES
    -- barcode, name, name_en, brand,
    -- kcal, protein, fat, carbs,
    -- vit A (mcg), vit C (mg), vit D (mcg), vit E (mg), vit B12 (mcg),
    -- package (g), serving (g), piece (g)
    ('5900531004537', 'Jogurt typu islandzkiego waniliowy (skyr)', 'Vanilla Icelandic-style yogurt (skyr)', 'Piątnica',
    82, 9.6, 0.0, 11.0,
    2.0, 0.0, 0.0, 0.0, 0.5,
    150.0, 150.0, 150.0),

    ('5903767004616', 'Jogurt kremowy z czarnymi porzeczkami oraz granolą', 'Creamy yogurt with blackcurrants and granola', 'Fruvita',
    164.0, 3.2, 7.6, 20.0,
    40.0, 2.0, 0.1, 0.3, 0.2,
    230.0, 230.0, 230.0),

    ('5902409702484', 'Jogurt kremowy z truskawkami oraz granolą', 'Creamy yogurt with strawberries and granola', 'Fruvita',
    165.0, 3.1, 7.6, 20.0,
    40.0, 2.0, 0.1, 0.3, 0.2,
    230.0, 230.0, 230.0),

    ('5904378243579', 'Szpinak BABY', 'Baby spinach', 'Vital fresh',
    23.0, 3.1, 0.0, 1.8,
    469.0, 28.0, 0.0, 2.0, 0.0,
    200.0, 100.0, 2.0),

    ('5903163612156', 'Odżywka białkowa WPC czekoladowa', 'Chocolate whey protein (WPC)', 'GO Active',
    367.0, 72.0, 5.3, 7.8,
    10.0, 0.0, 0.0, 0.0, 1.0,
    30.0, 30.0, 30.0),

    ('5900437028040', 'Protein shake waniliowy', 'Vanilla protein shake', 'Dr. Oetker',
    389.0, 45.6, 2.8, 47.8,
    10.0, 0.0, 0.0, 0.0, 1.0,
    18.0, 18.0, 18.0),

    -- Generic products without a barcode (used by the seed meals in init-meals.sql)
    (NULL, 'Płatki owsiane górskie', 'Rolled oats', NULL,
    372.0, 13.0, 7.0, 60.0,
    0.0, 0.0, 0.0, 0.4, 0.0,
    500.0, 40.0, NULL),

    (NULL, 'Skyr naturalny', 'Plain skyr', NULL,
    64.0, 11.0, 0.2, 4.0,
    5.0, 0.0, 0.0, 0.0, 0.5,
    150.0, 150.0, NULL),

    (NULL, 'Jajko kurze', 'Chicken egg', NULL,
    143.0, 12.6, 9.5, 0.7,
    160.0, 0.0, 2.0, 1.1, 0.9,
    600.0, 50.0, 50.0)
    ) AS v(barcode, name, name_en, brand,
    calories_100g, protein_100g, fats_100g, carbs_100g,
    vitamin_a_mcg_100g, vitamin_c_mg_100g, vitamin_d_mcg_100g, vitamin_e_mg_100g, vitamin_b12_mcg_100g,
    package_weight_g, serving_weight_g, piece_weight_g)
-- Skip products that already exist, so the script can run on every application start
WHERE NOT EXISTS (
    SELECT 1 FROM ingredient i
    WHERE i.name = v.name
   OR (v.barcode IS NOT NULL AND i.barcode = v.barcode)
    );
