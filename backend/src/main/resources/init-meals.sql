-- =========================================================
-- 1. Pełny posiłek (1 porcja, składnik wiodący, 2 składniki, 2 tagi)
-- =========================================================
INSERT INTO meal (
    id, user_id, name, default_servings, is_public,
    parent_meal_id, leading_ingredient_id, created_at
)
SELECT
    gen_random_uuid(),
    (SELECT id FROM users WHERE role = 'ADMIN' ORDER BY created_at ASC LIMIT 1),
    'Owsianka białkowa ze skyrem',
    1,
    true,
    NULL,
    (SELECT id FROM ingredient WHERE name = 'Płatki owsiane górskie' LIMIT 1),
    NOW()
WHERE NOT EXISTS (
    SELECT 1 FROM meal WHERE name = 'Owsianka białkowa ze skyrem' AND is_public = true
    );

-- Składnik 1
INSERT INTO meal_ingredient (id, meal_id, ingredient_id, weight_g)
SELECT
    gen_random_uuid(),
    (SELECT id FROM meal WHERE name = 'Owsianka białkowa ze skyrem' AND is_public = true LIMIT 1),
    (SELECT id FROM ingredient WHERE name = 'Płatki owsiane górskie' LIMIT 1),
    60.0
WHERE NOT EXISTS (
    SELECT 1 FROM meal_ingredient
    WHERE meal_id = (SELECT id FROM meal WHERE name = 'Owsianka białkowa ze skyrem' AND is_public = true LIMIT 1)
  AND ingredient_id = (SELECT id FROM ingredient WHERE name = 'Płatki owsiane górskie' LIMIT 1)
    );

-- Składnik 2
INSERT INTO meal_ingredient (id, meal_id, ingredient_id, weight_g)
SELECT
    gen_random_uuid(),
    (SELECT id FROM meal WHERE name = 'Owsianka białkowa ze skyrem' AND is_public = true LIMIT 1),
    (SELECT id FROM ingredient WHERE name = 'Skyr naturalny' LIMIT 1),
    150.0
WHERE NOT EXISTS (
    SELECT 1 FROM meal_ingredient
    WHERE meal_id = (SELECT id FROM meal WHERE name = 'Owsianka białkowa ze skyrem' AND is_public = true LIMIT 1)
  AND ingredient_id = (SELECT id FROM ingredient WHERE name = 'Skyr naturalny' LIMIT 1)
    );

-- Tag 1
INSERT INTO meal_tag (id, meal_id, tag_id)
SELECT
    gen_random_uuid(),
    (SELECT id FROM meal WHERE name = 'Owsianka białkowa ze skyrem' AND is_public = true LIMIT 1),
    (SELECT id FROM tag WHERE name = 'Śniadanie' LIMIT 1)
WHERE NOT EXISTS (
    SELECT 1 FROM meal_tag
    WHERE meal_id = (SELECT id FROM meal WHERE name = 'Owsianka białkowa ze skyrem' AND is_public = true LIMIT 1)
  AND tag_id = (SELECT id FROM tag WHERE name = 'Śniadanie' LIMIT 1)
    );

-- Tag 2
INSERT INTO meal_tag (id, meal_id, tag_id)
SELECT
    gen_random_uuid(),
    (SELECT id FROM meal WHERE name = 'Owsianka białkowa ze skyrem' AND is_public = true LIMIT 1),
    (SELECT id FROM tag WHERE name = 'Nabiał' LIMIT 1)
WHERE NOT EXISTS (
    SELECT 1 FROM meal_tag
    WHERE meal_id = (SELECT id FROM meal WHERE name = 'Owsianka białkowa ze skyrem' AND is_public = true LIMIT 1)
  AND tag_id = (SELECT id FROM tag WHERE name = 'Nabiał' LIMIT 1)
    );


-- =========================================================
-- 2. Posiłek wieloporcjowy (2 porcje, 1 składnik, 1 tag)
-- =========================================================
INSERT INTO meal (
    id, user_id, name, default_servings, is_public,
    parent_meal_id, leading_ingredient_id, created_at
)
SELECT
    gen_random_uuid(),
    (SELECT id FROM users WHERE role = 'ADMIN' ORDER BY created_at ASC LIMIT 1),
    'Jajecznica klasyczna',
    2,
    true,
    NULL,
    (SELECT id FROM ingredient WHERE name = 'Jajko kurze' LIMIT 1),
    NOW()
WHERE NOT EXISTS (
    SELECT 1 FROM meal WHERE name = 'Jajecznica klasyczna' AND is_public = true
    );

INSERT INTO meal_ingredient (id, meal_id, ingredient_id, weight_g)
SELECT
    gen_random_uuid(),
    (SELECT id FROM meal WHERE name = 'Jajecznica klasyczna' AND is_public = true LIMIT 1),
    (SELECT id FROM ingredient WHERE name = 'Jajko kurze' LIMIT 1),
    240.0
WHERE NOT EXISTS (
    SELECT 1 FROM meal_ingredient
    WHERE meal_id = (SELECT id FROM meal WHERE name = 'Jajecznica klasyczna' AND is_public = true LIMIT 1)
  AND ingredient_id = (SELECT id FROM ingredient WHERE name = 'Jajko kurze' LIMIT 1)
    );

INSERT INTO meal_tag (id, meal_id, tag_id)
SELECT
    gen_random_uuid(),
    (SELECT id FROM meal WHERE name = 'Jajecznica klasyczna' AND is_public = true LIMIT 1),
    (SELECT id FROM tag WHERE name = 'Wysokobiałkowe' LIMIT 1)
WHERE NOT EXISTS (
    SELECT 1 FROM meal_tag
    WHERE meal_id = (SELECT id FROM meal WHERE name = 'Jajecznica klasyczna' AND is_public = true LIMIT 1)
  AND tag_id = (SELECT id FROM tag WHERE name = 'Wysokobiałkowe' LIMIT 1)
    );


-- =========================================================
-- 3. Krótsza wersja (bez składnika wiodącego i bez tagów)
-- =========================================================
INSERT INTO meal (
    id, user_id, name, default_servings, is_public,
    parent_meal_id, leading_ingredient_id, created_at
)
SELECT
    gen_random_uuid(),
    (SELECT id FROM users WHERE role = 'ADMIN' ORDER BY created_at ASC LIMIT 1),
    'Omlet owsiany',
    1,
    true,
    NULL,
    NULL,
    NOW()
WHERE NOT EXISTS (
    SELECT 1 FROM meal WHERE name = 'Omlet owsiany' AND is_public = true
    );

INSERT INTO meal_ingredient (id, meal_id, ingredient_id, weight_g)
SELECT
    gen_random_uuid(),
    (SELECT id FROM meal WHERE name = 'Omlet owsiany' AND is_public = true LIMIT 1),
    (SELECT id FROM ingredient WHERE name = 'Jajko kurze' LIMIT 1),
    120.0
WHERE NOT EXISTS (
    SELECT 1 FROM meal_ingredient
    WHERE meal_id = (SELECT id FROM meal WHERE name = 'Omlet owsiany' AND is_public = true LIMIT 1)
  AND ingredient_id = (SELECT id FROM ingredient WHERE name = 'Jajko kurze' LIMIT 1)
    );

INSERT INTO meal_ingredient (id, meal_id, ingredient_id, weight_g)
SELECT
    gen_random_uuid(),
    (SELECT id FROM meal WHERE name = 'Omlet owsiany' AND is_public = true LIMIT 1),
    (SELECT id FROM ingredient WHERE name = 'Płatki owsiane górskie' LIMIT 1),
    40.0
WHERE NOT EXISTS (
    SELECT 1 FROM meal_ingredient
    WHERE meal_id = (SELECT id FROM meal WHERE name = 'Omlet owsiany' AND is_public = true LIMIT 1)
  AND ingredient_id = (SELECT id FROM ingredient WHERE name = 'Płatki owsiane górskie' LIMIT 1)
    );