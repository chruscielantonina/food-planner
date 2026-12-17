-- Seed data for the ingredient table. All values are per 100 g.
-- The script is idempotent: rows that already exist are skipped, so it can run on every startup.

-- 1. Branded products with barcodes (values from the product labels)
-- Seed data for the ingredient table. All values are per 100 g.
-- The script is idempotent: rows that already exist are skipped, so it can run on every startup.

-- 1. Branded products with barcodes (values from the product labels)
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

-- 2. Generic products without barcodes
-- Source: U.S. Department of Agriculture, Agricultural Research Service, FoodData Central, SR Legacy (2018).
-- The FDC id of every row is given in the comment above it. Nutrients missing in the source are stored as 0.
-- Portion, piece and package weights are typical values for products sold in Poland.
-- Piece weight is NULL for products bought by weight or volume (grains, oils, spices, berries, nuts).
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
    NULL, v.name, v.name_en, NULL,
    v.calories_100g, v.fats_100g, v.carbs_100g, v.protein_100g,
    v.vitamin_a_mcg_100g, v.vitamin_c_mg_100g, v.vitamin_d_mcg_100g, v.vitamin_e_mg_100g, v.vitamin_b12_mcg_100g,
    v.package_weight_g, v.serving_weight_g, v.piece_weight_g,
    true, false, NOW()
FROM (VALUES
    -- name, name_en,
    -- kcal, fat, carbs, protein (same order as on food labels),
    -- vit A (mcg), vit C (mg), vit D (mcg), vit E (mg), vit B12 (mcg),
    -- package (g), serving (g), piece (g)
    -- Dairy and eggs
    -- FDC 171287
    ('Jajko kurze', 'Chicken egg',
    143.0, 9.51, 0.72, 12.56,
    160.0, 0.0, 2.0, 1.05, 0.89,
    500.0, 50.0, 50.0),
    -- FDC 172217
    ('Mleko 3,2%', 'Milk 3.2%',
    61.0, 3.27, 4.78, 3.15,
    46.0, 0.0, 0.1, 0.07, 0.45,
    1000.0, 250.0, NULL),
    -- FDC 172205
    ('Mleko 2%', 'Milk 2%',
    50.0, 1.98, 4.8, 3.3,
    28.0, 0.2, 0.0, 0.03, 0.53,
    1000.0, 250.0, NULL),
    -- FDC 171284
    ('Jogurt naturalny', 'Plain yogurt',
    61.0, 3.25, 4.66, 3.47,
    27.0, 0.5, 0.1, 0.06, 0.37,
    400.0, 150.0, 150.0),
    -- FDC 170894
    ('Jogurt grecki naturalny 0%', 'Greek yogurt 0%',
    59.0, 0.39, 3.6, 10.19,
    1.0, 0.0, 0.0, 0.01, 0.75,
    400.0, 150.0, 150.0),
    -- FDC 172182
    ('Serek wiejski', 'Cottage cheese',
    81.0, 2.27, 4.76, 10.45,
    68.0, 0.0, 0.0, 0.08, 0.47,
    200.0, 200.0, 200.0),
    -- FDC 170904
    ('Kefir', 'Kefir',
    43.0, 1.02, 4.77, 3.79,
    171.0, 0.2, 1.0, 0.02, 0.29,
    400.0, 250.0, NULL),
    -- FDC 171257
    ('Śmietana kwaśna 18%', 'Sour cream 18%',
    198.0, 19.35, 4.63, 2.44,
    124.0, 0.9, 0.0, 0.38, 0.21,
    200.0, 30.0, NULL),
    -- FDC 170857
    ('Śmietanka 18%', 'Cream 18%',
    195.0, 19.1, 3.66, 2.96,
    120.0, 0.8, 1.1, 0.12, 0.14,
    200.0, 30.0, NULL),
    -- FDC 173430
    ('Masło', 'Butter',
    717.0, 81.11, 0.06, 0.85,
    684.0, 0.0, 0.0, 2.32, 0.17,
    200.0, 10.0, NULL),
    -- FDC 171241
    ('Ser gouda', 'Gouda cheese',
    356.0, 27.44, 2.22, 24.94,
    165.0, 0.0, 0.5, 0.24, 1.54,
    150.0, 20.0, 15.0),
    -- FDC 170845
    ('Mozzarella', 'Mozzarella',
    299.0, 22.14, 2.4, 22.17,
    179.0, 0.0, 0.4, 0.19, 2.28,
    125.0, 60.0, 125.0),
    -- FDC 173420
    ('Ser feta', 'Feta cheese',
    265.0, 21.49, 3.88, 14.21,
    125.0, 0.0, 0.4, 0.18, 1.69,
    200.0, 40.0, 40.0),
    -- FDC 170848
    ('Parmezan', 'Parmesan',
    392.0, 25.0, 3.22, 35.75,
    207.0, 0.0, 0.5, 0.22, 1.2,
    100.0, 10.0, NULL),
    -- FDC 170851
    ('Ricotta', 'Ricotta',
    150.0, 10.18, 7.27, 7.54,
    120.0, 0.0, 0.2, 0.11, 0.85,
    250.0, 60.0, 60.0),
    -- FDC 173432
    ('Mleko 0,5%', 'Skimmed milk 0.5%',
    35.0, 0.18, 4.86, 3.37,
    2.0, 0.0, 0.0, 0.01, 0.5,
    1000.0, 250.0, NULL),
    -- FDC 171278
    ('Mleko kozie', 'Goat milk',
    69.0, 4.14, 4.45, 3.56,
    57.0, 1.3, 1.3, 0.07, 0.07,
    500.0, 250.0, NULL),
    -- FDC 170874
    ('Maślanka', 'Buttermilk',
    40.0, 1.07, 4.79, 3.31,
    14.0, 1.0, 0.0, 0.05, 0.22,
    1000.0, 250.0, NULL),
    -- FDC 171304
    ('Jogurt grecki 10%', 'Greek yogurt 10%',
    97.0, 5.0, 3.98, 9.0,
    2.0, 0.0, 0.0, 0.01, 0.75,
    400.0, 150.0, NULL),
    -- FDC 173418
    ('Serek śmietankowy', 'Cream cheese',
    350.0, 34.44, 5.52, 6.15,
    308.0, 0.0, 0.0, 0.86, 0.22,
    200.0, 30.0, NULL),
    -- FDC 170847
    ('Mozzarella light', 'Light mozzarella',
    254.0, 15.92, 2.77, 24.26,
    127.0, 0.0, 0.3, 0.14, 0.82,
    125.0, 60.0, 125.0),
    -- FDC 173419
    ('Ser edamski', 'Edam cheese',
    357.0, 28.57, 1.43, 24.99,
    243.0, 0.0, 0.5, 0.24, 1.54,
    150.0, 20.0, 15.0),
    -- FDC 170899
    ('Ser cheddar', 'Cheddar cheese',
    410.0, 33.82, 2.13, 24.25,
    263.0, 0.0, 1.0, 0.78, 0.88,
    200.0, 20.0, 15.0),
    -- FDC 172178
    ('Camembert', 'Camembert',
    300.0, 24.26, 0.46, 19.8,
    241.0, 0.0, 0.4, 0.21, 1.3,
    120.0, 30.0, 120.0),
    -- FDC 172177
    ('Brie', 'Brie',
    334.0, 27.68, 0.45, 20.75,
    174.0, 0.0, 0.5, 0.24, 1.65,
    125.0, 30.0, 125.0),
    -- FDC 173435
    ('Ser kozi miękki', 'Soft goat cheese',
    264.0, 21.08, 0.0, 18.52,
    288.0, 0.0, 0.4, 0.18, 0.19,
    150.0, 30.0, NULL),
    -- FDC 173412
    ('Masło klarowane', 'Ghee',
    876.0, 99.48, 0.0, 0.28,
    840.0, 0.0, 0.0, 2.8, 0.01,
    250.0, 10.0, NULL),
    -- FDC 172191
    ('Jajko przepiórcze', 'Quail egg',
    158.0, 11.09, 0.41, 13.05,
    156.0, 0.0, 1.4, 1.08, 1.58,
    180.0, 50.0, 10.0),

    -- Meat and fish
    -- FDC 171077
    ('Pierś z kurczaka', 'Chicken breast',
    120.0, 2.62, 0.0, 22.5,
    9.0, 0.0, 0.0, 0.56, 0.21,
    500.0, 150.0, 200.0),
    -- FDC 173627
    ('Udo z kurczaka bez skóry', 'Chicken thigh, skinless',
    121.0, 4.12, 0.0, 19.66,
    7.0, 0.0, 0.0, 0.18, 0.61,
    500.0, 150.0, 100.0),
    -- FDC 174515
    ('Pierś z indyka', 'Turkey breast',
    114.0, 2.33, 0.0, 23.34,
    5.0, 0.0, 0.2, 0.09, 1.35,
    500.0, 150.0, 300.0),
    -- FDC 168263
    ('Schab wieprzowy', 'Pork loin',
    123.0, 3.09, 0.0, 23.75,
    1.0, 0.0, 0.6, 0.18, 0.41,
    500.0, 150.0, 150.0),
    -- FDC 167849
    ('Karkówka wieprzowa', 'Pork shoulder (neck)',
    186.0, 12.36, 0.0, 17.42,
    2.0, 0.0, 0.7, 0.22, 0.91,
    500.0, 150.0, 150.0),
    -- FDC 174030
    ('Wołowina mielona 10% tł.', 'Ground beef 10% fat',
    176.0, 10.0, 0.0, 20.0,
    4.0, 0.0, 0.1, 0.17, 2.21,
    500.0, 125.0, NULL),
    -- FDC 171816 (missing values from FDC 171820)
    ('Wołowina, udziec', 'Beef round',
    135.0, 4.09, 0.0, 22.91,
    0.0, 0.0, 0.0, 0.27, 1.62,
    500.0, 150.0, NULL),
    -- FDC 173864
    ('Szynka gotowana w plastrach', 'Sliced ham',
    164.0, 8.8, 3.63, 16.6,
    0.0, 4.0, 0.7, 0.08, 0.42,
    150.0, 30.0, 10.0),
    -- FDC 172954
    ('Kiełbasa wędzona', 'Smoked sausage',
    301.0, 26.56, 1.98, 12.07,
    0.0, 0.0, 1.1, 0.0, 1.51,
    400.0, 50.0, 100.0),
    -- FDC 175167
    ('Łosoś atlantycki', 'Atlantic salmon',
    208.0, 13.42, 0.0, 20.42,
    58.0, 3.9, 11.0, 3.55, 3.23,
    250.0, 125.0, 125.0),
    -- FDC 171955
    ('Dorsz', 'Cod',
    82.0, 0.67, 0.0, 17.81,
    12.0, 1.0, 0.9, 0.64, 0.91,
    400.0, 150.0, 150.0),
    -- FDC 173725 (missing values from FDC 175130)
    ('Mintaj', 'Alaska pollock',
    76.0, 0.82, 0.0, 17.17,
    0.0, 0.0, 0.0, 0.0, 0.0,
    400.0, 150.0, 100.0),
    -- FDC 175119
    ('Makrela', 'Mackerel',
    205.0, 13.89, 0.0, 18.6,
    50.0, 0.4, 16.1, 1.52, 8.71,
    300.0, 100.0, 100.0),
    -- FDC 175116
    ('Śledź', 'Herring',
    158.0, 9.04, 0.0, 17.96,
    28.0, 0.7, 4.2, 1.07, 13.67,
    300.0, 100.0, 100.0),
    -- FDC 173709
    ('Tuńczyk w sosie własnym', 'Tuna in water',
    86.0, 0.96, 0.0, 19.44,
    17.0, 0.0, 1.2, 0.33, 2.55,
    120.0, 80.0, 120.0),
    -- FDC 175179 (missing values from FDC 174210)
    ('Krewetki', 'Shrimp',
    85.0, 0.51, 0.0, 20.1,
    0.0, 0.0, 0.0, 0.0, 0.0,
    250.0, 100.0, NULL),
    -- FDC 171812
    ('Polędwica wołowa', 'Beef tenderloin',
    153.0, 6.52, 0.0, 22.12,
    0.0, 0.0, 0.0, 0.32, 1.09,
    500.0, 150.0, 150.0),
    -- FDC 171505
    ('Mięso mielone z indyka', 'Ground turkey',
    148.0, 7.66, 0.0, 19.66,
    20.0, 0.0, 0.4, 0.09, 1.0,
    500.0, 125.0, NULL),
    -- FDC 168372
    ('Mięso mielone wieprzowe', 'Ground pork',
    218.0, 16.0, 0.44, 17.99,
    0.0, 0.0, 0.4, 0.45, 0.73,
    500.0, 125.0, NULL),
    -- FDC 171060
    ('Wątróbka drobiowa', 'Chicken liver',
    119.0, 4.83, 0.73, 16.92,
    3296.0, 17.9, 0.0, 0.7, 16.58,
    500.0, 100.0, NULL),
    -- FDC 172390
    ('Skrzydełka z kurczaka', 'Chicken wings',
    191.0, 12.85, 0.0, 17.52,
    9.0, 0.0, 0.1, 0.64, 0.25,
    1000.0, 150.0, 90.0),
    -- FDC 172410
    ('Pierś z kaczki bez skóry', 'Duck breast, skinless',
    135.0, 5.95, 0.94, 18.28,
    24.0, 5.8, 0.1, 0.7, 0.4,
    400.0, 150.0, 200.0),
    -- FDC 175269
    ('Cielęcina', 'Veal',
    107.0, 1.76, 0.0, 21.28,
    0.0, 0.0, 0.0, 0.29, 1.05,
    500.0, 150.0, 150.0),
    -- FDC 172508
    ('Jagnięcina', 'Lamb',
    134.0, 5.28, 0.0, 20.21,
    0.0, 0.0, 0.0, 0.22, 2.73,
    500.0, 150.0, 150.0),
    -- FDC 168277
    ('Boczek wędzony', 'Smoked bacon',
    393.0, 37.13, 0.0, 13.66,
    11.0, 0.0, 0.4, 0.43, 0.5,
    200.0, 30.0, 15.0),
    -- FDC 172938
    ('Salami', 'Salami',
    407.0, 33.72, 1.6, 22.58,
    0.0, 0.0, 0.0, 0.0, 2.8,
    100.0, 30.0, 5.0),
    -- FDC 172964
    ('Parówki wieprzowe', 'Pork frankfurters',
    269.0, 23.68, 0.28, 12.81,
    79.0, 2.0, 0.0, 0.0, 0.49,
    250.0, 100.0, 50.0),
    -- FDC 173717
    ('Pstrąg', 'Rainbow trout',
    141.0, 6.18, 0.0, 19.94,
    84.0, 2.9, 15.9, 2.34, 4.3,
    300.0, 150.0, 300.0),
    -- FDC 175176
    ('Tilapia', 'Tilapia',
    96.0, 1.7, 0.0, 20.08,
    0.0, 0.0, 3.1, 0.4, 1.58,
    400.0, 150.0, 120.0),
    -- FDC 175128
    ('Sandacz', 'Zander',
    93.0, 1.22, 0.0, 19.14,
    21.0, 0.0, 0.0, 0.0, 2.0,
    400.0, 150.0, 150.0),
    -- FDC 171952
    ('Karp', 'Carp',
    127.0, 5.6, 0.0, 17.83,
    9.0, 1.6, 24.7, 0.63, 1.53,
    600.0, 150.0, 150.0),
    -- FDC 174200
    ('Halibut', 'Halibut',
    91.0, 1.33, 0.0, 18.56,
    20.0, 0.0, 4.7, 0.61, 1.1,
    300.0, 150.0, 150.0),
    -- FDC 173687
    ('Łosoś wędzony', 'Smoked salmon',
    117.0, 4.32, 0.0, 18.28,
    26.0, 0.0, 17.1, 1.35, 3.26,
    100.0, 50.0, NULL),
    -- FDC 175139
    ('Sardynki w oleju', 'Sardines in oil',
    208.0, 11.45, 0.0, 24.62,
    32.0, 0.0, 4.8, 2.04, 8.94,
    120.0, 90.0, NULL),
    -- FDC 173708
    ('Tuńczyk w oleju', 'Tuna in oil',
    198.0, 8.21, 0.0, 29.13,
    23.0, 0.0, 6.7, 0.87, 2.2,
    120.0, 80.0, NULL),
    -- FDC 174223
    ('Kalmary', 'Squid',
    92.0, 1.38, 3.08, 15.58,
    10.0, 4.7, 0.0, 1.2, 1.3,
    400.0, 100.0, NULL),
    -- FDC 174216
    ('Małże', 'Mussels',
    86.0, 2.24, 3.69, 11.9,
    48.0, 8.0, 0.0, 0.55, 12.0,
    500.0, 100.0, NULL),

    -- Grains, bread and pasta
    -- FDC 173904
    ('Płatki owsiane', 'Rolled oats',
    379.0, 6.52, 67.7, 13.15,
    0.0, 0.0, 0.0, 0.42, 0.0,
    500.0, 50.0, NULL),
    -- FDC 169756
    ('Ryż biały', 'White rice',
    365.0, 0.66, 79.95, 7.13,
    0.0, 0.0, 0.0, 0.11, 0.0,
    1000.0, 70.0, NULL),
    -- FDC 169703
    ('Ryż brązowy', 'Brown rice',
    367.0, 3.2, 76.25, 7.54,
    0.0, 0.0, 0.0, 0.6, 0.0,
    1000.0, 70.0, NULL),
    -- FDC 169736
    ('Makaron pszenny', 'Wheat pasta',
    371.0, 1.51, 74.67, 13.04,
    0.0, 0.0, 0.0, 0.11, 0.0,
    500.0, 80.0, NULL),
    -- FDC 169738
    ('Makaron pełnoziarnisty', 'Whole wheat pasta',
    352.0, 2.93, 73.37, 13.87,
    0.0, 0.0, 0.0, 0.46, 0.0,
    500.0, 80.0, NULL),
    -- FDC 170685
    ('Kasza gryczana', 'Buckwheat groats',
    346.0, 2.71, 74.95, 11.73,
    0.0, 0.0, 0.0, 0.0, 0.0,
    400.0, 70.0, NULL),
    -- FDC 169702
    ('Kasza jaglana', 'Millet groats',
    378.0, 4.22, 72.85, 11.02,
    0.0, 0.0, 0.0, 0.05, 0.0,
    400.0, 70.0, NULL),
    -- FDC 170284
    ('Kasza jęczmienna pęczak', 'Pearl barley',
    352.0, 1.16, 77.72, 9.91,
    1.0, 0.0, 0.0, 0.02, 0.0,
    400.0, 70.0, NULL),
    -- FDC 169699
    ('Kasza kuskus', 'Couscous',
    376.0, 0.64, 77.43, 12.76,
    0.0, 0.0, 0.0, 0.0, 0.0,
    400.0, 70.0, NULL),
    -- FDC 170688
    ('Kasza bulgur', 'Bulgur',
    342.0, 1.33, 75.87, 12.29,
    0.0, 0.0, 0.0, 0.06, 0.0,
    400.0, 70.0, NULL),
    -- FDC 168874
    ('Komosa ryżowa', 'Quinoa',
    368.0, 6.07, 64.16, 14.12,
    1.0, 0.0, 0.0, 2.44, 0.0,
    250.0, 70.0, NULL),
    -- FDC 172688
    ('Chleb pełnoziarnisty', 'Whole wheat bread',
    252.0, 3.5, 42.71, 12.45,
    0.0, 0.0, 0.0, 2.66, 0.0,
    500.0, 70.0, 35.0),
    -- FDC 172684
    ('Chleb żytni', 'Rye bread',
    259.0, 3.3, 48.3, 8.5,
    0.0, 0.4, 0.0, 0.33, 0.0,
    500.0, 70.0, 35.0),
    -- FDC 174924
    ('Chleb pszenny', 'White bread',
    266.0, 3.33, 49.42, 8.85,
    0.0, 0.0, 0.0, 0.22, 0.0,
    500.0, 60.0, 30.0),
    -- FDC 172793
    ('Bułka pszenna', 'Bread roll',
    310.0, 6.47, 52.04, 10.86,
    1.0, 0.2, 0.0, 0.28, 0.13,
    300.0, 60.0, 60.0),
    -- FDC 175037
    ('Tortilla pszenna', 'Wheat tortilla',
    306.0, 7.99, 49.38, 8.2,
    0.0, 0.0, 0.0, 0.0, 0.0,
    250.0, 60.0, 60.0),
    -- FDC 169761
    ('Mąka pszenna', 'Wheat flour',
    364.0, 0.98, 76.31, 10.33,
    0.0, 0.0, 0.0, 0.06, 0.0,
    1000.0, 50.0, NULL),
    -- FDC 170250
    ('Wafle ryżowe', 'Rice cakes',
    387.0, 2.8, 81.5, 8.2,
    0.0, 0.0, 0.0, 1.24, 0.0,
    130.0, 20.0, 10.0),
    -- FDC 171646
    ('Granola', 'Granola',
    489.0, 24.31, 53.88, 13.67,
    1.0, 1.2, 0.0, 11.1, 0.0,
    350.0, 40.0, NULL),
    -- FDC 169758
    ('Ryż parboiled', 'Parboiled rice',
    374.0, 1.03, 80.89, 7.51,
    0.0, 0.0, 0.0, 0.03, 0.0,
    1000.0, 70.0, NULL),
    -- FDC 168931
    ('Ryż do sushi', 'Sushi rice',
    358.0, 0.52, 79.15, 6.5,
    0.0, 0.0, 0.0, 0.0, 0.0,
    500.0, 70.0, NULL),
    -- FDC 173916
    ('Kasza manna', 'Semolina',
    369.0, 0.5, 78.0, 10.6,
    0.0, 0.0, 0.0, 0.11, 0.0,
    500.0, 40.0, NULL),
    -- FDC 169745
    ('Orkisz', 'Spelt',
    338.0, 2.43, 70.19, 14.57,
    0.0, 0.0, 0.0, 0.79, 0.0,
    500.0, 70.0, NULL),
    -- FDC 170682
    ('Amarantus', 'Amaranth',
    371.0, 7.02, 65.25, 13.56,
    0.0, 4.2, 0.0, 1.19, 0.0,
    300.0, 50.0, NULL),
    -- FDC 174648
    ('Płatki kukurydziane', 'Corn flakes',
    384.0, 0.91, 88.01, 5.9,
    981.0, 65.0, 7.1, 0.02, 5.36,
    500.0, 30.0, NULL),
    -- FDC 169722
    ('Otręby pszenne', 'Wheat bran',
    216.0, 4.25, 64.51, 15.55,
    0.0, 0.0, 0.0, 1.49, 0.0,
    200.0, 15.0, NULL),
    -- FDC 169742
    ('Makaron ryżowy', 'Rice noodles',
    364.0, 0.56, 80.18, 5.95,
    0.0, 0.0, 0.0, 0.11, 0.0,
    200.0, 70.0, NULL),
    -- FDC 169731
    ('Makaron jajeczny', 'Egg noodles',
    384.0, 4.44, 71.27, 14.16,
    17.0, 0.0, 0.3, 0.37, 0.29,
    250.0, 80.0, NULL),
    -- FDC 169727
    ('Makaron świeży', 'Fresh pasta',
    288.0, 2.3, 54.73, 11.31,
    14.0, 0.0, 0.0, 0.0, 0.31,
    250.0, 125.0, NULL),
    -- FDC 168013
    ('Chleb wieloziarnisty', 'Multigrain bread',
    265.0, 4.23, 43.34, 13.36,
    0.0, 0.1, 0.0, 0.37, 0.0,
    500.0, 70.0, 35.0),
    -- FDC 172678
    ('Chleb owsiany', 'Oat bread',
    269.0, 4.4, 48.5, 8.4,
    5.0, 0.0, 0.0, 0.48, 0.03,
    400.0, 70.0, 35.0),
    -- FDC 172675
    ('Bagietka', 'Baguette',
    272.0, 2.42, 51.88, 10.75,
    0.0, 0.0, 0.0, 0.21, 0.0,
    250.0, 60.0, 250.0),
    -- FDC 174915
    ('Pita', 'Pita bread',
    275.0, 1.2, 55.7, 9.1,
    0.0, 0.0, 0.0, 0.3, 0.0,
    300.0, 60.0, 60.0),
    -- FDC 172739
    ('Pieczywo chrupkie żytnie', 'Rye crispbread',
    366.0, 1.3, 82.2, 7.9,
    0.0, 0.0, 0.0, 0.81, 0.0,
    200.0, 20.0, 10.0),
    -- FDC 168893
    ('Mąka pełnoziarnista', 'Whole wheat flour',
    340.0, 2.5, 71.97, 13.21,
    0.0, 0.0, 0.0, 0.71, 0.0,
    1000.0, 50.0, NULL),
    -- FDC 168886
    ('Mąka żytnia', 'Rye flour',
    349.0, 1.52, 75.43, 10.88,
    0.0, 0.0, 0.0, 1.43, 0.0,
    1000.0, 50.0, NULL),
    -- FDC 174928
    ('Bułka tarta', 'Breadcrumbs',
    395.0, 5.3, 71.98, 13.35,
    0.0, 0.0, 0.0, 0.08, 0.35,
    450.0, 20.0, NULL),
    -- FDC 169698
    ('Skrobia kukurydziana', 'Cornstarch',
    381.0, 0.05, 91.27, 0.26,
    0.0, 0.0, 0.0, 0.0, 0.0,
    400.0, 10.0, NULL),
    -- FDC 172790
    ('Ciasto francuskie', 'Puff pastry',
    551.0, 38.1, 45.1, 7.3,
    0.0, 0.0, 0.0, 0.54, 0.0,
    375.0, 100.0, NULL),
    -- FDC 170246
    ('Popcorn', 'Popcorn',
    382.0, 4.2, 77.9, 12.0,
    1.0, 0.0, 0.0, 0.0, 0.0,
    100.0, 25.0, NULL),

    -- Vegetables
    -- FDC 170457
    ('Pomidor', 'Tomato',
    18.0, 0.2, 3.89, 0.88,
    42.0, 13.7, 0.0, 0.54, 0.0,
    500.0, 120.0, 120.0),
    -- FDC 168409
    ('Ogórek', 'Cucumber',
    15.0, 0.11, 3.63, 0.65,
    5.0, 2.8, 0.0, 0.03, 0.0,
    500.0, 100.0, 180.0),
    -- FDC 170108
    ('Papryka czerwona', 'Red bell pepper',
    26.0, 0.3, 6.03, 0.99,
    157.0, 127.7, 0.0, 1.58, 0.0,
    500.0, 100.0, 150.0),
    -- FDC 170427
    ('Papryka zielona', 'Green bell pepper',
    20.0, 0.17, 4.64, 0.86,
    18.0, 80.4, 0.0, 0.37, 0.0,
    500.0, 100.0, 150.0),
    -- FDC 170393
    ('Marchew', 'Carrot',
    41.0, 0.24, 9.58, 0.93,
    835.0, 5.9, 0.0, 0.66, 0.0,
    1000.0, 80.0, 80.0),
    -- FDC 170000
    ('Cebula', 'Onion',
    40.0, 0.1, 9.34, 1.1,
    0.0, 7.4, 0.0, 0.02, 0.0,
    1000.0, 50.0, 100.0),
    -- FDC 169230
    ('Czosnek', 'Garlic',
    149.0, 0.5, 33.06, 6.36,
    0.0, 31.2, 0.0, 0.08, 0.0,
    50.0, 5.0, 5.0),
    -- FDC 170026
    ('Ziemniaki', 'Potatoes',
    77.0, 0.09, 17.49, 2.05,
    0.0, 19.7, 0.0, 0.01, 0.0,
    2000.0, 200.0, 100.0),
    -- FDC 168482
    ('Batat', 'Sweet potato',
    86.0, 0.05, 20.12, 1.57,
    709.0, 2.4, 0.0, 0.26, 0.0,
    1000.0, 200.0, 250.0),
    -- FDC 170379
    ('Brokuł', 'Broccoli',
    34.0, 0.37, 6.64, 2.82,
    31.0, 89.2, 0.0, 0.78, 0.0,
    400.0, 150.0, 400.0),
    -- FDC 169986
    ('Kalafior', 'Cauliflower',
    25.0, 0.28, 4.97, 1.92,
    0.0, 48.2, 0.0, 0.08, 0.0,
    600.0, 150.0, 600.0),
    -- FDC 168462
    ('Szpinak', 'Spinach',
    23.0, 0.39, 3.63, 2.86,
    469.0, 28.1, 0.0, 2.03, 0.0,
    200.0, 100.0, NULL),
    -- FDC 169247
    ('Sałata rzymska', 'Romaine lettuce',
    17.0, 0.3, 3.29, 1.23,
    436.0, 4.0, 0.0, 0.13, 0.0,
    300.0, 50.0, 300.0),
    -- FDC 169248
    ('Sałata lodowa', 'Iceberg lettuce',
    14.0, 0.14, 2.97, 0.9,
    25.0, 2.8, 0.0, 0.18, 0.0,
    500.0, 50.0, 500.0),
    -- FDC 169975
    ('Kapusta biała', 'White cabbage',
    25.0, 0.1, 5.8, 1.28,
    5.0, 36.6, 0.0, 0.15, 0.0,
    1500.0, 100.0, 1500.0),
    -- FDC 169291
    ('Cukinia', 'Zucchini',
    17.0, 0.32, 3.11, 1.21,
    10.0, 17.9, 0.0, 0.12, 0.0,
    500.0, 150.0, 250.0),
    -- FDC 169251
    ('Pieczarki', 'White mushrooms',
    22.0, 0.34, 3.26, 3.09,
    0.0, 2.1, 0.2, 0.01, 0.04,
    500.0, 100.0, 20.0),
    -- FDC 169145
    ('Burak', 'Beetroot',
    43.0, 0.17, 9.56, 1.61,
    2.0, 4.9, 0.0, 0.04, 0.0,
    1000.0, 100.0, 150.0),
    -- FDC 170016
    ('Groszek zielony mrożony', 'Frozen green peas',
    77.0, 0.4, 13.62, 5.22,
    103.0, 18.0, 0.0, 0.02, 0.0,
    450.0, 80.0, NULL),
    -- FDC 169214
    ('Kukurydza konserwowa', 'Canned sweet corn',
    67.0, 1.22, 14.34, 2.29,
    2.0, 1.8, 0.0, 0.09, 0.0,
    340.0, 60.0, NULL),
    -- FDC 170051
    ('Pomidory z puszki', 'Canned tomatoes',
    16.0, 0.25, 3.47, 0.79,
    20.0, 12.6, 0.0, 0.59, 0.0,
    400.0, 200.0, NULL),
    -- FDC 170459
    ('Koncentrat pomidorowy', 'Tomato paste',
    82.0, 0.47, 18.91, 4.32,
    76.0, 21.9, 0.0, 4.3, 0.0,
    200.0, 20.0, NULL),
    -- FDC 169246
    ('Por', 'Leek',
    61.0, 0.3, 14.15, 1.5,
    83.0, 12.0, 0.0, 0.92, 0.0,
    200.0, 50.0, 200.0),
    -- FDC 169988
    ('Seler naciowy', 'Celery',
    14.0, 0.17, 2.97, 0.69,
    22.0, 3.1, 0.0, 0.27, 0.0,
    500.0, 50.0, 40.0),
    -- FDC 170416
    ('Natka pietruszki', 'Parsley',
    36.0, 0.79, 6.33, 2.97,
    421.0, 133.0, 0.0, 0.75, 0.0,
    50.0, 5.0, NULL),
    -- FDC 168421
    ('Jarmuż', 'Kale',
    35.0, 1.49, 4.42, 2.92,
    241.0, 93.4, 0.0, 0.66, 0.0,
    200.0, 50.0, NULL),
    -- FDC 168448
    ('Dynia', 'Pumpkin',
    26.0, 0.1, 6.5, 1.0,
    426.0, 9.0, 0.0, 1.06, 0.0,
    1500.0, 150.0, 1500.0),
    -- FDC 169276
    ('Rzodkiewka', 'Radish',
    16.0, 0.1, 3.4, 0.68,
    0.0, 14.8, 0.0, 0.0, 0.0,
    200.0, 50.0, 10.0),
    -- FDC 169961
    ('Fasolka szparagowa', 'Green beans',
    31.0, 0.22, 6.97, 1.83,
    35.0, 12.2, 0.0, 0.41, 0.0,
    450.0, 150.0, NULL),
    -- FDC 169228
    ('Bakłażan', 'Eggplant',
    25.0, 0.18, 5.88, 0.98,
    1.0, 2.2, 0.0, 0.3, 0.0,
    300.0, 150.0, 300.0),
    -- FDC 169387
    ('Rukola', 'Arugula',
    25.0, 0.66, 3.65, 2.58,
    119.0, 15.0, 0.0, 0.43, 0.0,
    125.0, 30.0, NULL),
    -- FDC 170005
    ('Szczypiorek', 'Spring onion',
    32.0, 0.19, 7.34, 1.83,
    50.0, 18.8, 0.0, 0.55, 0.0,
    50.0, 5.0, NULL),
    -- FDC 172233
    ('Koperek', 'Dill',
    43.0, 1.12, 7.02, 3.46,
    386.0, 85.0, 0.0, 0.0, 0.0,
    50.0, 5.0, NULL),
    -- FDC 169279
    ('Kapusta kiszona', 'Sauerkraut',
    19.0, 0.14, 4.28, 0.91,
    1.0, 14.7, 0.0, 0.14, 0.0,
    900.0, 100.0, NULL),
    -- FDC 168558
    ('Ogórek kiszony', 'Pickled cucumber',
    12.0, 0.3, 2.41, 0.5,
    6.0, 2.3, 0.0, 0.03, 0.0,
    900.0, 60.0, 60.0),
    -- FDC 169998
    ('Kukurydza świeża', 'Sweet corn',
    86.0, 1.35, 18.7, 3.27,
    9.0, 6.8, 0.0, 0.07, 0.0,
    500.0, 100.0, 250.0),
    -- FDC 168389
    ('Szparagi', 'Asparagus',
    20.0, 0.12, 3.88, 2.2,
    38.0, 5.6, 0.0, 1.13, 0.0,
    500.0, 100.0, 20.0),
    -- FDC 170383
    ('Brukselka', 'Brussels sprouts',
    43.0, 0.3, 8.95, 3.38,
    38.0, 85.0, 0.0, 0.88, 0.0,
    500.0, 100.0, 10.0),
    -- FDC 169977
    ('Kapusta czerwona', 'Red cabbage',
    31.0, 0.16, 7.37, 1.43,
    56.0, 57.0, 0.0, 0.11, 0.0,
    1000.0, 100.0, 1000.0),
    -- FDC 169979
    ('Kapusta pekińska', 'Chinese cabbage',
    16.0, 0.2, 3.23, 1.2,
    16.0, 27.0, 0.0, 0.12, 0.0,
    800.0, 100.0, 800.0),
    -- FDC 170388
    ('Kapusta włoska', 'Savoy cabbage',
    27.0, 0.1, 6.1, 2.0,
    50.0, 31.0, 0.0, 0.17, 0.0,
    800.0, 100.0, 800.0),
    -- FDC 168424
    ('Kalarepa', 'Kohlrabi',
    27.0, 0.1, 6.2, 1.7,
    2.0, 62.0, 0.0, 0.48, 0.0,
    500.0, 100.0, 200.0),
    -- FDC 170400
    ('Seler korzeniowy', 'Celeriac',
    42.0, 0.3, 9.2, 1.5,
    0.0, 8.0, 0.0, 0.36, 0.0,
    500.0, 80.0, 500.0),
    -- FDC 170417
    ('Pasternak', 'Parsnip',
    75.0, 0.3, 17.99, 1.2,
    0.0, 17.0, 0.0, 1.49, 0.0,
    500.0, 80.0, 150.0),
    -- FDC 170377
    ('Bób', 'Broad beans',
    72.0, 0.6, 11.7, 5.6,
    18.0, 33.0, 0.0, 0.0, 0.0,
    500.0, 100.0, NULL),
    -- FDC 168410
    ('Edamame', 'Edamame',
    109.0, 4.73, 7.61, 11.22,
    0.0, 9.7, 0.0, 0.72, 0.0,
    400.0, 100.0, NULL),
    -- FDC 170499
    ('Szalotka', 'Shallot',
    72.0, 0.1, 16.8, 2.5,
    0.0, 8.0, 0.0, 0.04, 0.0,
    250.0, 30.0, 30.0),
    -- FDC 169231
    ('Imbir', 'Ginger',
    80.0, 0.75, 17.77, 1.82,
    0.0, 5.0, 0.0, 0.26, 0.0,
    100.0, 5.0, 50.0),
    -- FDC 170106
    ('Papryczka chili', 'Chili pepper',
    40.0, 0.44, 8.81, 1.87,
    48.0, 143.7, 0.0, 0.69, 0.0,
    50.0, 5.0, 15.0),
    -- FDC 169383
    ('Papryka żółta', 'Yellow bell pepper',
    27.0, 0.21, 6.32, 1.0,
    10.0, 183.5, 0.0, 0.0, 0.0,
    500.0, 100.0, 150.0),
    -- FDC 169096
    ('Oliwki zielone', 'Green olives',
    145.0, 15.32, 3.84, 1.03,
    20.0, 0.0, 0.0, 3.81, 0.0,
    300.0, 30.0, NULL),
    -- FDC 169094
    ('Oliwki czarne', 'Black olives',
    116.0, 10.9, 6.04, 0.84,
    17.0, 0.9, 0.0, 1.65, 0.0,
    300.0, 30.0, NULL),
    -- FDC 169384
    ('Pomidory suszone w oleju', 'Sun-dried tomatoes in oil',
    213.0, 14.08, 23.33, 5.06,
    64.0, 101.8, 0.0, 0.0, 0.0,
    280.0, 30.0, NULL),
    -- FDC 170460
    ('Passata pomidorowa', 'Tomato passata',
    38.0, 0.21, 8.98, 1.65,
    26.0, 10.6, 0.0, 1.97, 0.0,
    500.0, 150.0, NULL),
    -- FDC 170375
    ('Botwina', 'Beet greens',
    22.0, 0.13, 4.33, 2.2,
    316.0, 30.0, 0.0, 1.5, 0.0,
    500.0, 100.0, NULL),
    -- FDC 170010
    ('Groszek cukrowy', 'Snow peas',
    42.0, 0.2, 7.55, 2.8,
    54.0, 60.0, 0.0, 0.39, 0.0,
    250.0, 100.0, NULL),
    -- FDC 169957
    ('Kiełki fasoli mung', 'Mung bean sprouts',
    30.0, 0.18, 5.94, 3.04,
    1.0, 13.2, 0.0, 0.1, 0.0,
    200.0, 50.0, NULL),
    -- FDC 168580
    ('Boczniaki', 'Oyster mushrooms',
    33.0, 0.41, 6.09, 3.31,
    2.0, 0.0, 0.7, 0.0, 0.0,
    400.0, 100.0, NULL),
    -- FDC 169242
    ('Grzyby shiitake', 'Shiitake mushrooms',
    34.0, 0.49, 6.79, 2.24,
    0.0, 0.0, 0.4, 0.0, 0.0,
    200.0, 100.0, NULL),
    -- FDC 168422
    ('Kurki', 'Chanterelles',
    32.0, 0.53, 6.86, 1.49,
    0.0, 0.0, 5.3, 0.0, 0.0,
    250.0, 100.0, NULL),
    -- FDC 169255
    ('Pieczarki portobello', 'Portobello mushrooms',
    22.0, 0.35, 3.87, 2.11,
    0.0, 0.0, 0.3, 0.02, 0.05,
    300.0, 100.0, 100.0),
    -- FDC 169287
    ('Szpinak mrożony', 'Frozen spinach',
    29.0, 0.57, 4.21, 3.63,
    586.0, 5.5, 0.0, 2.9, 0.0,
    450.0, 150.0, NULL),
    -- FDC 169968
    ('Brokuł mrożony', 'Frozen broccoli',
    26.0, 0.29, 4.78, 2.81,
    52.0, 56.4, 0.0, 1.22, 0.0,
    450.0, 150.0, NULL),
    -- FDC 170471
    ('Mieszanka warzyw mrożonych', 'Frozen mixed vegetables',
    72.0, 0.52, 13.47, 3.33,
    254.0, 10.4, 0.0, 0.0, 0.0,
    450.0, 150.0, NULL),
    -- FDC 169225
    ('Ogórek obrany', 'Peeled cucumber',
    10.0, 0.16, 2.16, 0.59,
    4.0, 3.2, 0.0, 0.03, 0.0,
    500.0, 100.0, 150.0),

    -- Fruit
    -- FDC 171688
    ('Jabłko', 'Apple',
    52.0, 0.17, 13.81, 0.26,
    3.0, 4.6, 0.0, 0.18, 0.0,
    1000.0, 150.0, 180.0),
    -- FDC 173944
    ('Banan', 'Banana',
    89.0, 0.33, 22.84, 1.09,
    3.0, 8.7, 0.0, 0.1, 0.0,
    1000.0, 120.0, 120.0),
    -- FDC 169097
    ('Pomarańcza', 'Orange',
    47.0, 0.12, 11.75, 0.94,
    11.0, 53.2, 0.0, 0.18, 0.0,
    1000.0, 150.0, 200.0),
    -- FDC 167762
    ('Truskawki', 'Strawberries',
    32.0, 0.3, 7.68, 0.67,
    1.0, 58.8, 0.0, 0.29, 0.0,
    500.0, 150.0, NULL),
    -- FDC 171711
    ('Borówki amerykańskie', 'Blueberries',
    57.0, 0.33, 14.49, 0.74,
    3.0, 9.7, 0.0, 0.57, 0.0,
    250.0, 100.0, NULL),
    -- FDC 167755
    ('Maliny', 'Raspberries',
    52.0, 0.65, 11.94, 1.2,
    2.0, 26.2, 0.0, 0.87, 0.0,
    125.0, 100.0, NULL),
    -- FDC 169118
    ('Gruszka', 'Pear',
    57.0, 0.14, 15.23, 0.36,
    1.0, 4.3, 0.0, 0.12, 0.0,
    1000.0, 150.0, 180.0),
    -- FDC 174683
    ('Winogrona', 'Grapes',
    69.0, 0.16, 18.1, 0.72,
    3.0, 3.2, 0.0, 0.19, 0.0,
    500.0, 100.0, NULL),
    -- FDC 168153
    ('Kiwi', 'Kiwi',
    61.0, 0.52, 14.66, 1.14,
    4.0, 92.7, 0.0, 1.46, 0.0,
    500.0, 75.0, 75.0),
    -- FDC 167746
    ('Cytryna', 'Lemon',
    29.0, 0.3, 9.32, 1.1,
    1.0, 53.0, 0.0, 0.15, 0.0,
    500.0, 30.0, 100.0),
    -- FDC 169949
    ('Śliwki', 'Plums',
    46.0, 0.28, 11.42, 0.7,
    17.0, 9.5, 0.0, 0.26, 0.0,
    500.0, 100.0, 35.0),
    -- FDC 171719
    ('Czereśnie', 'Sweet cherries',
    63.0, 0.2, 16.01, 1.06,
    3.0, 7.0, 0.0, 0.07, 0.0,
    500.0, 100.0, NULL),
    -- FDC 171705
    ('Awokado', 'Avocado',
    160.0, 14.66, 8.53, 2.0,
    7.0, 10.0, 0.0, 2.07, 0.0,
    140.0, 70.0, 140.0),
    -- FDC 168164
    ('Rodzynki', 'Raisins',
    301.0, 0.2, 80.02, 3.28,
    0.0, 3.2, 0.0, 0.12, 0.0,
    200.0, 20.0, NULL),
    -- FDC 168191
    ('Daktyle', 'Dates',
    277.0, 0.15, 74.97, 1.81,
    7.0, 0.0, 0.0, 0.0, 0.0,
    200.0, 20.0, NULL),
    -- FDC 169105
    ('Mandarynka', 'Mandarin',
    53.0, 0.31, 13.34, 0.81,
    34.0, 26.7, 0.0, 0.2, 0.0,
    1000.0, 80.0, 80.0),
    -- FDC 174673
    ('Grejpfrut', 'Grapefruit',
    42.0, 0.14, 10.66, 0.77,
    58.0, 31.2, 0.0, 0.13, 0.0,
    1000.0, 150.0, 300.0),
    -- FDC 167765
    ('Arbuz', 'Watermelon',
    30.0, 0.15, 7.55, 0.61,
    28.0, 8.1, 0.0, 0.05, 0.0,
    3000.0, 200.0, 3000.0),
    -- FDC 169092
    ('Melon', 'Melon',
    34.0, 0.19, 8.16, 0.84,
    169.0, 36.7, 0.0, 0.05, 0.0,
    1000.0, 150.0, 1000.0),
    -- FDC 169124
    ('Ananas', 'Pineapple',
    50.0, 0.12, 13.12, 0.54,
    3.0, 47.8, 0.0, 0.02, 0.0,
    1000.0, 150.0, 1000.0),
    -- FDC 171697
    ('Morele', 'Apricots',
    48.0, 0.39, 11.12, 1.4,
    96.0, 10.0, 0.0, 0.89, 0.0,
    500.0, 100.0, 40.0),
    -- FDC 169914
    ('Nektarynka', 'Nectarine',
    44.0, 0.32, 10.55, 1.06,
    17.0, 5.4, 0.0, 0.77, 0.0,
    1000.0, 140.0, 140.0),
    -- FDC 169928
    ('Brzoskwinia', 'Peach',
    39.0, 0.25, 9.54, 0.91,
    16.0, 6.6, 0.0, 0.73, 0.0,
    1000.0, 150.0, 150.0),
    -- FDC 169910
    ('Mango', 'Mango',
    60.0, 0.38, 14.98, 0.82,
    54.0, 36.4, 0.0, 0.9, 0.0,
    300.0, 150.0, 300.0),
    -- FDC 173946
    ('Jeżyny', 'Blackberries',
    43.0, 0.49, 9.61, 1.39,
    11.0, 21.0, 0.0, 1.17, 0.0,
    125.0, 100.0, NULL),
    -- FDC 173963
    ('Czarne porzeczki', 'Blackcurrants',
    63.0, 0.41, 15.38, 1.4,
    12.0, 181.0, 0.0, 1.0, 0.0,
    250.0, 100.0, NULL),
    -- FDC 173030
    ('Agrest', 'Gooseberries',
    44.0, 0.58, 10.18, 0.88,
    15.0, 27.7, 0.0, 0.37, 0.0,
    250.0, 100.0, NULL),
    -- FDC 173954
    ('Wiśnie', 'Sour cherries',
    50.0, 0.3, 12.18, 1.0,
    64.0, 10.0, 0.0, 0.07, 0.0,
    500.0, 100.0, NULL),
    -- FDC 169134
    ('Granat', 'Pomegranate',
    83.0, 1.17, 18.7, 1.67,
    0.0, 10.2, 0.0, 0.6, 0.0,
    250.0, 80.0, 250.0),
    -- FDC 168155
    ('Limonka', 'Lime',
    30.0, 0.2, 10.54, 0.7,
    2.0, 29.1, 0.0, 0.22, 0.0,
    500.0, 30.0, 70.0),
    -- FDC 167758
    ('Rabarbar', 'Rhubarb',
    21.0, 0.2, 4.54, 0.9,
    5.0, 8.0, 0.0, 0.27, 0.0,
    500.0, 100.0, 100.0),
    -- FDC 168173
    ('Truskawki mrożone', 'Frozen strawberries',
    35.0, 0.11, 9.13, 0.43,
    2.0, 41.2, 0.0, 0.29, 0.0,
    450.0, 150.0, NULL),
    -- FDC 173950
    ('Borówki mrożone', 'Frozen blueberries',
    51.0, 0.64, 12.17, 0.42,
    2.0, 2.5, 0.0, 0.48, 0.0,
    450.0, 100.0, NULL),
    -- FDC 174665
    ('Figi suszone', 'Dried figs',
    249.0, 0.93, 63.87, 3.3,
    0.0, 1.2, 0.0, 0.35, 0.0,
    200.0, 30.0, 20.0),
    -- FDC 173941
    ('Morele suszone', 'Dried apricots',
    241.0, 0.51, 62.64, 3.39,
    180.0, 1.0, 0.0, 4.33, 0.0,
    200.0, 30.0, 8.0),
    -- FDC 168162
    ('Śliwki suszone', 'Prunes',
    240.0, 0.38, 63.88, 2.18,
    39.0, 0.6, 0.0, 0.43, 0.0,
    200.0, 30.0, 10.0),
    -- FDC 171723
    ('Żurawina suszona', 'Dried cranberries',
    308.0, 1.09, 82.8, 0.17,
    2.0, 0.2, 0.0, 2.1, 0.0,
    150.0, 20.0, NULL),
    -- FDC 170170
    ('Wiórki kokosowe', 'Desiccated coconut',
    660.0, 64.53, 23.65, 6.88,
    0.0, 1.5, 0.0, 0.44, 0.0,
    200.0, 10.0, NULL),
    -- FDC 169098
    ('Sok pomarańczowy', 'Orange juice',
    45.0, 0.2, 10.4, 0.7,
    10.0, 50.0, 0.0, 0.04, 0.0,
    1000.0, 250.0, NULL),

    -- Legumes and alternatives
    -- FDC 174284
    ('Soczewica czerwona', 'Red lentils',
    358.0, 2.17, 63.1, 23.91,
    3.0, 1.7, 0.0, 0.0, 0.0,
    400.0, 60.0, NULL),
    -- FDC 173800
    ('Ciecierzyca z puszki', 'Canned chickpeas',
    139.0, 2.77, 22.53, 7.05,
    1.0, 0.1, 0.0, 0.29, 0.0,
    240.0, 100.0, NULL),
    -- FDC 174285
    ('Fasola czerwona z puszki', 'Canned red kidney beans',
    124.0, 1.05, 21.49, 7.98,
    0.0, 0.2, 0.0, 0.0, 0.0,
    240.0, 100.0, NULL),
    -- FDC 175204
    ('Fasola biała z puszki', 'Canned white beans',
    114.0, 0.29, 21.2, 7.26,
    0.0, 0.0, 0.0, 0.79, 0.0,
    240.0, 100.0, NULL),
    -- FDC 172475
    ('Tofu naturalne', 'Plain tofu',
    144.0, 8.72, 2.78, 17.27,
    0.0, 0.2, 0.0, 0.0, 0.0,
    180.0, 100.0, 180.0),
    -- FDC 175218
    ('Napój sojowy', 'Soy drink',
    41.0, 1.65, 3.29, 2.88,
    0.0, 0.0, 1.2, 0.0, 1.23,
    1000.0, 250.0, NULL),
    -- FDC 174832
    ('Napój migdałowy niesłodzony', 'Almond drink, unsweetened',
    15.0, 0.96, 1.31, 0.4,
    0.0, 0.0, 1.0, 6.33, 0.0,
    1000.0, 250.0, NULL),
    -- FDC 174289
    ('Hummus', 'Hummus',
    237.0, 17.82, 15.0, 7.78,
    1.0, 0.0, 0.0, 1.54, 0.0,
    200.0, 40.0, NULL),
    -- FDC 172420
    ('Soczewica zielona', 'Green lentils',
    352.0, 1.06, 63.35, 24.63,
    2.0, 4.5, 0.0, 0.49, 0.0,
    400.0, 60.0, NULL),
    -- FDC 173756
    ('Ciecierzyca sucha', 'Dried chickpeas',
    378.0, 6.04, 62.95, 20.47,
    3.0, 4.0, 0.0, 0.82, 0.0,
    500.0, 60.0, NULL),
    -- FDC 175202
    ('Fasola biała sucha', 'Dried white beans',
    333.0, 0.85, 60.27, 23.36,
    0.0, 0.0, 0.0, 0.21, 0.0,
    500.0, 60.0, NULL),
    -- FDC 173744
    ('Fasola czerwona sucha', 'Dried red kidney beans',
    337.0, 1.06, 61.29, 22.53,
    0.0, 4.5, 0.0, 0.21, 0.0,
    500.0, 60.0, NULL),
    -- FDC 173734
    ('Fasola czarna sucha', 'Dried black beans',
    341.0, 1.42, 62.36, 21.6,
    0.0, 0.0, 0.0, 0.21, 0.0,
    500.0, 60.0, NULL),
    -- FDC 175238
    ('Fasola czarna z puszki', 'Canned black beans',
    91.0, 0.29, 16.55, 6.03,
    0.0, 2.7, 0.0, 0.62, 0.0,
    240.0, 100.0, NULL),
    -- FDC 172428
    ('Groch łuskany', 'Split peas',
    364.0, 3.89, 61.63, 23.12,
    7.0, 1.8, 0.0, 0.12, 0.0,
    500.0, 60.0, NULL),
    -- FDC 174272
    ('Tempeh', 'Tempeh',
    192.0, 10.8, 7.64, 20.29,
    0.0, 0.0, 0.0, 0.0, 0.08,
    200.0, 100.0, NULL),

    -- Nuts and seeds
    -- FDC 170567
    ('Migdały', 'Almonds',
    579.0, 49.93, 21.55, 21.15,
    0.0, 0.0, 0.0, 25.63, 0.0,
    200.0, 30.0, NULL),
    -- FDC 170187
    ('Orzechy włoskie', 'Walnuts',
    654.0, 65.21, 13.71, 15.23,
    1.0, 1.3, 0.0, 0.7, 0.0,
    200.0, 30.0, NULL),
    -- FDC 170162
    ('Orzechy nerkowca', 'Cashew nuts',
    553.0, 43.85, 30.19, 18.22,
    0.0, 0.5, 0.0, 0.9, 0.0,
    200.0, 30.0, NULL),
    -- FDC 170581
    ('Orzechy laskowe', 'Hazelnuts',
    628.0, 60.75, 16.7, 14.95,
    1.0, 6.3, 0.0, 15.03, 0.0,
    200.0, 30.0, NULL),
    -- FDC 172470
    ('Masło orzechowe', 'Peanut butter',
    598.0, 51.36, 22.31, 22.21,
    0.0, 0.0, 0.0, 9.1, 0.0,
    350.0, 20.0, NULL),
    -- FDC 170562
    ('Słonecznik łuskany', 'Sunflower seeds',
    584.0, 51.46, 20.0, 20.78,
    3.0, 1.4, 0.0, 35.17, 0.0,
    200.0, 20.0, NULL),
    -- FDC 170556
    ('Pestki dyni', 'Pumpkin seeds',
    559.0, 49.05, 10.71, 30.23,
    1.0, 1.9, 0.0, 2.18, 0.0,
    200.0, 20.0, NULL),
    -- FDC 170554
    ('Nasiona chia', 'Chia seeds',
    486.0, 30.74, 42.12, 16.54,
    0.0, 1.6, 0.0, 0.5, 0.0,
    200.0, 15.0, NULL),
    -- FDC 169414
    ('Siemię lniane', 'Flaxseed',
    534.0, 42.16, 28.88, 18.29,
    0.0, 0.6, 0.0, 0.31, 0.0,
    250.0, 10.0, NULL),
    -- FDC 170184
    ('Pistacje', 'Pistachios',
    560.0, 45.32, 27.17, 20.16,
    26.0, 5.6, 0.0, 2.86, 0.0,
    150.0, 30.0, NULL),
    -- FDC 170569
    ('Orzechy brazylijskie', 'Brazil nuts',
    659.0, 67.1, 11.74, 14.32,
    0.0, 0.7, 0.0, 5.65, 0.0,
    150.0, 20.0, 5.0),
    -- FDC 170182
    ('Orzechy pekan', 'Pecans',
    691.0, 71.97, 13.86, 9.17,
    3.0, 1.1, 0.0, 1.4, 0.0,
    150.0, 30.0, NULL),
    -- FDC 170178
    ('Orzechy makadamia', 'Macadamia nuts',
    718.0, 75.77, 13.82, 7.91,
    0.0, 1.2, 0.0, 0.54, 0.0,
    150.0, 30.0, NULL),
    -- FDC 172430
    ('Orzeszki ziemne', 'Peanuts',
    567.0, 49.24, 16.13, 25.8,
    0.0, 0.0, 0.0, 8.33, 0.0,
    200.0, 30.0, NULL),
    -- FDC 170150
    ('Sezam', 'Sesame seeds',
    573.0, 49.67, 23.45, 17.73,
    0.0, 0.0, 0.0, 0.25, 0.0,
    100.0, 10.0, NULL),
    -- FDC 170189
    ('Tahini', 'Tahini',
    595.0, 53.76, 21.19, 17.0,
    3.0, 0.0, 0.0, 0.25, 0.0,
    300.0, 15.0, NULL),
    -- FDC 168588
    ('Masło migdałowe', 'Almond butter',
    614.0, 55.5, 18.82, 20.96,
    0.0, 0.0, 0.0, 24.21, 0.0,
    250.0, 20.0, NULL),
    -- FDC 171330
    ('Mak', 'Poppy seeds',
    525.0, 41.56, 28.13, 17.99,
    0.0, 1.0, 0.0, 1.77, 0.0,
    200.0, 10.0, NULL),

    -- Fats, condiments and spices
    -- FDC 171413
    ('Oliwa z oliwek', 'Olive oil',
    884.0, 100.0, 0.0, 0.0,
    0.0, 0.0, 0.0, 14.35, 0.0,
    500.0, 10.0, NULL),
    -- FDC 172336
    ('Olej rzepakowy', 'Rapeseed oil',
    884.0, 100.0, 0.0, 0.0,
    0.0, 0.0, 0.0, 17.46, 0.0,
    1000.0, 10.0, NULL),
    -- FDC 169640
    ('Miód', 'Honey',
    304.0, 0.0, 82.4, 0.3,
    0.0, 0.5, 0.0, 0.0, 0.0,
    400.0, 15.0, NULL),
    -- FDC 169655
    ('Cukier', 'Sugar',
    387.0, 0.0, 99.98, 0.0,
    0.0, 0.0, 0.0, 0.0, 0.0,
    1000.0, 5.0, NULL),
    -- FDC 169641
    ('Dżem', 'Jam',
    278.0, 0.07, 68.86, 0.37,
    0.0, 8.8, 0.0, 0.12, 0.0,
    280.0, 20.0, NULL),
    -- FDC 171009
    ('Majonez', 'Mayonnaise',
    680.0, 74.85, 0.57, 0.96,
    16.0, 0.0, 0.2, 3.28, 0.12,
    400.0, 15.0, NULL),
    -- FDC 172234
    ('Musztarda', 'Mustard',
    60.0, 3.34, 5.83, 3.74,
    5.0, 0.3, 0.0, 0.36, 0.0,
    180.0, 10.0, NULL),
    -- FDC 168556
    ('Ketchup', 'Ketchup',
    101.0, 0.1, 27.4, 1.04,
    26.0, 4.1, 0.0, 1.46, 0.0,
    480.0, 15.0, NULL),
    -- FDC 170173
    ('Mleczko kokosowe', 'Coconut milk',
    197.0, 21.33, 2.81, 2.02,
    0.0, 1.0, 0.0, 0.0, 0.0,
    400.0, 100.0, NULL),
    -- FDC 169593
    ('Kakao', 'Cocoa powder',
    228.0, 13.7, 57.9, 19.6,
    0.0, 0.0, 0.0, 0.1, 0.0,
    150.0, 10.0, NULL),
    -- FDC 170273
    ('Czekolada gorzka 70%', 'Dark chocolate 70%',
    598.0, 42.63, 45.9, 7.79,
    2.0, 0.0, 0.0, 0.59, 0.28,
    100.0, 20.0, NULL),
    -- FDC 171329
    ('Papryka słodka mielona', 'Ground paprika',
    282.0, 12.89, 53.99, 14.14,
    2463.0, 0.9, 0.0, 29.1, 0.0,
    20.0, 2.0, NULL),
    -- FDC 170931
    ('Pieprz czarny', 'Black pepper',
    251.0, 3.26, 63.95, 10.39,
    27.0, 0.0, 0.0, 1.04, 0.0,
    20.0, 1.0, NULL),
    -- FDC 173468
    ('Sól', 'Salt',
    0.0, 0.0, 0.0, 0.0,
    0.0, 0.0, 0.0, 0.0, 0.0,
    1000.0, 1.0, NULL),
    -- FDC 171320
    ('Cynamon', 'Cinnamon',
    247.0, 1.24, 80.59, 3.99,
    15.0, 3.8, 0.0, 2.32, 0.0,
    15.0, 2.0, NULL),
    -- FDC 172232
    ('Bazylia świeża', 'Fresh basil',
    23.0, 0.64, 2.65, 3.15,
    264.0, 18.0, 0.0, 0.8, 0.0,
    30.0, 5.0, NULL),
    -- FDC 171412
    ('Olej kokosowy', 'Coconut oil',
    892.0, 99.06, 0.0, 0.0,
    0.0, 0.0, 0.0, 0.11, 0.0,
    500.0, 10.0, NULL),
    -- FDC 167702
    ('Olej lniany', 'Flaxseed oil',
    884.0, 99.98, 0.0, 0.11,
    0.0, 0.0, 0.0, 0.47, 0.0,
    250.0, 10.0, NULL),
    -- FDC 174277
    ('Sos sojowy', 'Soy sauce',
    53.0, 0.57, 4.93, 8.14,
    0.0, 0.0, 0.0, 0.0, 0.0,
    150.0, 15.0, NULL),
    -- FDC 172241
    ('Ocet balsamiczny', 'Balsamic vinegar',
    88.0, 0.0, 17.03, 0.49,
    0.0, 0.0, 0.0, 0.0, 0.0,
    250.0, 10.0, NULL),
    -- FDC 173469
    ('Ocet jabłkowy', 'Apple cider vinegar',
    21.0, 0.0, 0.93, 0.0,
    0.0, 0.0, 0.0, 0.0, 0.0,
    500.0, 10.0, NULL),
    -- FDC 169661
    ('Syrop klonowy', 'Maple syrup',
    260.0, 0.06, 67.04, 0.04,
    0.0, 0.0, 0.0, 0.0, 0.0,
    250.0, 15.0, NULL),
    -- FDC 173472
    ('Chrzan tarty', 'Prepared horseradish',
    48.0, 0.69, 11.29, 1.18,
    0.0, 24.9, 0.0, 0.01, 0.0,
    180.0, 10.0, NULL),
    -- FDC 171192
    ('Sos pomidorowy do makaronu', 'Pasta sauce',
    50.0, 1.61, 7.43, 1.39,
    31.0, 2.0, 0.0, 2.4, 0.0,
    500.0, 125.0, NULL),
    -- FDC 173594
    ('Majonez light', 'Light mayonnaise',
    238.0, 22.22, 9.23, 0.37,
    8.0, 0.0, 0.0, 2.19, 0.0,
    400.0, 15.0, NULL),
    -- FDC 168833
    ('Cukier brązowy', 'Brown sugar',
    380.0, 0.0, 98.09, 0.12,
    0.0, 0.0, 0.0, 0.0, 0.0,
    500.0, 5.0, NULL),
    -- FDC 169656
    ('Cukier puder', 'Powdered sugar',
    389.0, 0.0, 99.77, 0.0,
    0.0, 0.0, 0.0, 0.0, 0.0,
    400.0, 5.0, NULL),
    -- FDC 167587
    ('Czekolada mleczna', 'Milk chocolate',
    535.0, 29.66, 59.4, 7.65,
    59.0, 0.0, 0.0, 0.51, 0.75,
    100.0, 20.0, 5.0),
    -- FDC 175043
    ('Drożdże suszone', 'Dry yeast',
    325.0, 7.61, 41.22, 40.44,
    0.0, 0.3, 0.0, 0.0, 0.07,
    7.0, 7.0, NULL),
    -- FDC 172803
    ('Proszek do pieczenia', 'Baking powder',
    53.0, 0.0, 27.7, 0.0,
    0.0, 0.0, 0.0, 0.0, 0.0,
    30.0, 5.0, NULL),
    -- FDC 169599
    ('Żelatyna', 'Gelatin',
    335.0, 0.1, 0.0, 85.6,
    0.0, 0.0, 0.0, 0.0, 0.0,
    50.0, 10.0, NULL),
    -- FDC 172231
    ('Kurkuma', 'Turmeric',
    312.0, 3.25, 67.14, 9.68,
    0.0, 0.7, 0.0, 4.43, 0.0,
    20.0, 2.0, NULL),
    -- FDC 170924
    ('Curry', 'Curry powder',
    325.0, 14.01, 55.83, 14.29,
    1.0, 0.7, 0.0, 25.24, 0.0,
    20.0, 2.0, NULL),
    -- FDC 171328
    ('Oregano suszone', 'Dried oregano',
    265.0, 4.28, 68.92, 9.0,
    85.0, 2.3, 0.0, 18.26, 0.0,
    10.0, 1.0, NULL),
    -- FDC 170938
    ('Tymianek suszony', 'Dried thyme',
    276.0, 7.43, 63.94, 9.11,
    190.0, 50.0, 0.0, 7.48, 0.0,
    10.0, 1.0, NULL),
    -- FDC 170923
    ('Kmin rzymski', 'Cumin',
    375.0, 22.27, 44.24, 17.81,
    64.0, 7.7, 0.0, 3.33, 0.0,
    20.0, 2.0, NULL),
    -- FDC 170926
    ('Imbir mielony', 'Ground ginger',
    335.0, 4.24, 71.62, 8.98,
    2.0, 0.7, 0.0, 0.0, 0.0,
    20.0, 2.0, NULL),
    -- FDC 171325
    ('Czosnek granulowany', 'Garlic powder',
    331.0, 0.73, 72.73, 16.55,
    0.0, 1.2, 0.0, 0.67, 0.0,
    30.0, 2.0, NULL),
    -- FDC 171326
    ('Gałka muszkatołowa', 'Nutmeg',
    525.0, 36.31, 49.29, 5.84,
    5.0, 3.0, 0.0, 0.0, 0.0,
    10.0, 1.0, NULL),
    -- FDC 170928
    ('Majeranek', 'Marjoram',
    271.0, 7.04, 60.56, 12.66,
    403.0, 51.4, 0.0, 1.69, 0.0,
    8.0, 1.0, NULL),
    -- FDC 171315
    ('Ziele angielskie', 'Allspice',
    263.0, 8.69, 72.12, 6.09,
    27.0, 39.2, 0.0, 0.0, 0.0,
    15.0, 1.0, NULL),
    -- FDC 170917
    ('Liść laurowy', 'Bay leaf',
    313.0, 8.36, 74.97, 7.61,
    309.0, 46.5, 0.0, 0.0, 0.0,
    5.0, 1.0, NULL),
    -- FDC 171319
    ('Chili mielone', 'Chili powder',
    282.0, 14.28, 49.7, 13.46,
    1483.0, 0.7, 0.0, 38.14, 0.0,
    20.0, 1.0, NULL),
    -- FDC 171317
    ('Bazylia suszona', 'Dried basil',
    233.0, 4.07, 47.75, 22.98,
    37.0, 0.8, 0.0, 10.7, 0.0,
    10.0, 1.0, NULL)
    ) AS v(name, name_en,
    calories_100g, fats_100g, carbs_100g, protein_100g,
    vitamin_a_mcg_100g, vitamin_c_mg_100g, vitamin_d_mcg_100g, vitamin_e_mg_100g, vitamin_b12_mcg_100g,
    package_weight_g, serving_weight_g, piece_weight_g)
WHERE NOT EXISTS (
    SELECT 1 FROM ingredient i WHERE LOWER(i.name) = LOWER(v.name)
    );
