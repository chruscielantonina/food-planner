INSERT INTO ingredient (
    id, user_id, barcode, name, name_en, brand,
    calories_100g, fats_100g, carbs_100g, protein_100g,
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
    -- kcal, fat, carbs, protein (same order as on food labels),
    -- vit A (mcg), vit C (mg), vit D (mcg), vit E (mg), vit B12 (mcg),
    -- package (g), serving (g), piece (g)
    ('5900531004537', 'Jogurt typu islandzkiego waniliowy (skyr)', 'Vanilla Icelandic-style yogurt (skyr)', 'Piątnica',
    82, 0.0, 11.0, 9.6,
    2.0, 0.0, 0.0, 0.0, 0.5,
    150.0, 150.0, 150.0),

    ('5903767004616', 'Jogurt kremowy z czarnymi porzeczkami oraz granolą', 'Creamy yogurt with blackcurrants and granola', 'Fruvita',
    164.0, 7.6, 20.0, 3.2,
    40.0, 2.0, 0.1, 0.3, 0.2,
    230.0, 230.0, 230.0),

    ('5902409702484', 'Jogurt kremowy z truskawkami oraz granolą', 'Creamy yogurt with strawberries and granola', 'Fruvita',
    165.0, 7.6, 20.0, 3.1,
    40.0, 2.0, 0.1, 0.3, 0.2,
    230.0, 230.0, 230.0),

    ('5904378243579', 'Szpinak BABY', 'Baby spinach', 'Vital fresh',
    23.0, 0.0, 1.8, 3.1,
    469.0, 28.0, 0.0, 2.0, 0.0,
    200.0, 100.0, 2.0),

    ('5903163612156', 'Odżywka białkowa WPC czekoladowa', 'Chocolate whey protein (WPC)', 'GO Active',
    367.0, 5.3, 7.8, 72.0,
    10.0, 0.0, 0.0, 0.0, 1.0,
    30.0, 30.0, 30.0),

    ('5900437028040', 'Protein shake waniliowy', 'Vanilla protein shake', 'Dr. Oetker',
    389.0, 2.8, 47.8, 45.6,
    10.0, 0.0, 0.0, 0.0, 1.0,
    18.0, 18.0, 18.0)
    ) AS v(barcode, name, name_en, brand,
    calories_100g, fats_100g, carbs_100g, protein_100g,
    vitamin_a_mcg_100g, vitamin_c_mg_100g, vitamin_d_mcg_100g, vitamin_e_mg_100g, vitamin_b12_mcg_100g,
    package_weight_g, serving_weight_g, piece_weight_g)
    ON CONFLICT (barcode) DO NOTHING;