-- =========================================================
-- 1. Full meal (1 serving, leading ingredient, 2 ingredients, 2 tags)
-- =========================================================
INSERT INTO meal (
    id, user_id, name, name_en, default_servings, is_public,
    parent_meal_id, leading_ingredient_id, created_at
)
SELECT
    gen_random_uuid(),
    (SELECT id FROM users WHERE role = 'ADMIN' ORDER BY created_at ASC LIMIT 1),
    'Owsianka białkowa ze skyrem',
    'Protein oatmeal with skyr',
    1,
    true,
    NULL,
    (SELECT id FROM ingredient WHERE name = 'Płatki owsiane górskie' LIMIT 1),
    NOW()
WHERE NOT EXISTS (
    SELECT 1 FROM meal WHERE name = 'Owsianka białkowa ze skyrem' AND is_public = true
    );

-- Ingredient 1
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

-- Ingredient 2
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
-- 2. Multi-serving meal (2 servings, 1 ingredient, 1 tag)
-- =========================================================
INSERT INTO meal (
    id, user_id, name, name_en, default_servings, is_public,
    parent_meal_id, leading_ingredient_id, created_at
)
SELECT
    gen_random_uuid(),
    (SELECT id FROM users WHERE role = 'ADMIN' ORDER BY created_at ASC LIMIT 1),
    'Jajecznica klasyczna',
    'Classic scrambled eggs',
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
-- 3. Shorter version (no leading ingredient and no tags)
-- =========================================================
INSERT INTO meal (
    id, user_id, name, name_en, default_servings, is_public,
    parent_meal_id, leading_ingredient_id, created_at
)
SELECT
    gen_random_uuid(),
    (SELECT id FROM users WHERE role = 'ADMIN' ORDER BY created_at ASC LIMIT 1),
    'Omlet owsiany',
    'Oat omelette',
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

-- =========================================================
-- 4. Recipe steps (ordered by step_order)
-- =========================================================

INSERT INTO meal_recipe_step (meal_id, step_order, instruction)
SELECT
    (SELECT id FROM meal WHERE name = 'Owsianka białkowa ze skyrem' AND is_public = true LIMIT 1),
    0,
    'Zagotuj ok. 150 ml wody i wsyp płatki owsiane.'
WHERE EXISTS (SELECT 1 FROM meal WHERE name = 'Owsianka białkowa ze skyrem' AND is_public = true)
  AND NOT EXISTS (
    SELECT 1 FROM meal_recipe_step
    WHERE meal_id = (SELECT id FROM meal WHERE name = 'Owsianka białkowa ze skyrem' AND is_public = true LIMIT 1)
  AND step_order = 0
    );

INSERT INTO meal_recipe_step (meal_id, step_order, instruction)
SELECT
    (SELECT id FROM meal WHERE name = 'Owsianka białkowa ze skyrem' AND is_public = true LIMIT 1),
    1,
    'Gotuj na małym ogniu 3–4 minuty, często mieszając.'
WHERE EXISTS (SELECT 1 FROM meal WHERE name = 'Owsianka białkowa ze skyrem' AND is_public = true)
  AND NOT EXISTS (
    SELECT 1 FROM meal_recipe_step
    WHERE meal_id = (SELECT id FROM meal WHERE name = 'Owsianka białkowa ze skyrem' AND is_public = true LIMIT 1)
  AND step_order = 1
    );

INSERT INTO meal_recipe_step (meal_id, step_order, instruction)
SELECT
    (SELECT id FROM meal WHERE name = 'Owsianka białkowa ze skyrem' AND is_public = true LIMIT 1),
    2,
    'Zdejmij z ognia i odstaw na minutę, aby lekko przestygło.'
WHERE EXISTS (SELECT 1 FROM meal WHERE name = 'Owsianka białkowa ze skyrem' AND is_public = true)
  AND NOT EXISTS (
    SELECT 1 FROM meal_recipe_step
    WHERE meal_id = (SELECT id FROM meal WHERE name = 'Owsianka białkowa ze skyrem' AND is_public = true LIMIT 1)
  AND step_order = 2
    );

INSERT INTO meal_recipe_step (meal_id, step_order, instruction)
SELECT
    (SELECT id FROM meal WHERE name = 'Owsianka białkowa ze skyrem' AND is_public = true LIMIT 1),
    3,
    'Wmieszaj skyr i podawaj od razu.'
WHERE EXISTS (SELECT 1 FROM meal WHERE name = 'Owsianka białkowa ze skyrem' AND is_public = true)
  AND NOT EXISTS (
    SELECT 1 FROM meal_recipe_step
    WHERE meal_id = (SELECT id FROM meal WHERE name = 'Owsianka białkowa ze skyrem' AND is_public = true LIMIT 1)
  AND step_order = 3
    );

INSERT INTO meal_recipe_step (meal_id, step_order, instruction)
SELECT
    (SELECT id FROM meal WHERE name = 'Jajecznica klasyczna' AND is_public = true LIMIT 1),
    0,
    'Rozgrzej patelnię na średnim ogniu.'
WHERE EXISTS (SELECT 1 FROM meal WHERE name = 'Jajecznica klasyczna' AND is_public = true)
  AND NOT EXISTS (
    SELECT 1 FROM meal_recipe_step
    WHERE meal_id = (SELECT id FROM meal WHERE name = 'Jajecznica klasyczna' AND is_public = true LIMIT 1)
  AND step_order = 0
    );

INSERT INTO meal_recipe_step (meal_id, step_order, instruction)
SELECT
    (SELECT id FROM meal WHERE name = 'Jajecznica klasyczna' AND is_public = true LIMIT 1),
    1,
    'Wbij jajka do miski i roztrzep je widelcem.'
WHERE EXISTS (SELECT 1 FROM meal WHERE name = 'Jajecznica klasyczna' AND is_public = true)
  AND NOT EXISTS (
    SELECT 1 FROM meal_recipe_step
    WHERE meal_id = (SELECT id FROM meal WHERE name = 'Jajecznica klasyczna' AND is_public = true LIMIT 1)
  AND step_order = 1
    );

INSERT INTO meal_recipe_step (meal_id, step_order, instruction)
SELECT
    (SELECT id FROM meal WHERE name = 'Jajecznica klasyczna' AND is_public = true LIMIT 1),
    2,
    'Wlej jajka na patelnię i mieszaj powoli, aż się zetną.'
WHERE EXISTS (SELECT 1 FROM meal WHERE name = 'Jajecznica klasyczna' AND is_public = true)
  AND NOT EXISTS (
    SELECT 1 FROM meal_recipe_step
    WHERE meal_id = (SELECT id FROM meal WHERE name = 'Jajecznica klasyczna' AND is_public = true LIMIT 1)
  AND step_order = 2
    );

INSERT INTO meal_recipe_step (meal_id, step_order, instruction)
SELECT
    (SELECT id FROM meal WHERE name = 'Jajecznica klasyczna' AND is_public = true LIMIT 1),
    3,
    'Zdejmij z ognia, gdy są jeszcze lekko wilgotne, i podawaj.'
WHERE EXISTS (SELECT 1 FROM meal WHERE name = 'Jajecznica klasyczna' AND is_public = true)
  AND NOT EXISTS (
    SELECT 1 FROM meal_recipe_step
    WHERE meal_id = (SELECT id FROM meal WHERE name = 'Jajecznica klasyczna' AND is_public = true LIMIT 1)
  AND step_order = 3
    );

INSERT INTO meal_recipe_step (meal_id, step_order, instruction)
SELECT
    (SELECT id FROM meal WHERE name = 'Omlet owsiany' AND is_public = true LIMIT 1),
    0,
    'Zmiksuj lub roztrzep jajka z płatkami owsianymi.'
WHERE EXISTS (SELECT 1 FROM meal WHERE name = 'Omlet owsiany' AND is_public = true)
  AND NOT EXISTS (
    SELECT 1 FROM meal_recipe_step
    WHERE meal_id = (SELECT id FROM meal WHERE name = 'Omlet owsiany' AND is_public = true LIMIT 1)
  AND step_order = 0
    );

INSERT INTO meal_recipe_step (meal_id, step_order, instruction)
SELECT
    (SELECT id FROM meal WHERE name = 'Omlet owsiany' AND is_public = true LIMIT 1),
    1,
    'Odstaw masę na 5 minut, aby płatki napęczniały.'
WHERE EXISTS (SELECT 1 FROM meal WHERE name = 'Omlet owsiany' AND is_public = true)
  AND NOT EXISTS (
    SELECT 1 FROM meal_recipe_step
    WHERE meal_id = (SELECT id FROM meal WHERE name = 'Omlet owsiany' AND is_public = true LIMIT 1)
  AND step_order = 1
    );

INSERT INTO meal_recipe_step (meal_id, step_order, instruction)
SELECT
    (SELECT id FROM meal WHERE name = 'Omlet owsiany' AND is_public = true LIMIT 1),
    2,
    'Wylej masę na rozgrzaną patelnię i smaż 2–3 minuty.'
WHERE EXISTS (SELECT 1 FROM meal WHERE name = 'Omlet owsiany' AND is_public = true)
  AND NOT EXISTS (
    SELECT 1 FROM meal_recipe_step
    WHERE meal_id = (SELECT id FROM meal WHERE name = 'Omlet owsiany' AND is_public = true LIMIT 1)
  AND step_order = 2
    );

INSERT INTO meal_recipe_step (meal_id, step_order, instruction)
SELECT
    (SELECT id FROM meal WHERE name = 'Omlet owsiany' AND is_public = true LIMIT 1),
    3,
    'Przewróć omlet i smaż jeszcze minutę.'
WHERE EXISTS (SELECT 1 FROM meal WHERE name = 'Omlet owsiany' AND is_public = true)
  AND NOT EXISTS (
    SELECT 1 FROM meal_recipe_step
    WHERE meal_id = (SELECT id FROM meal WHERE name = 'Omlet owsiany' AND is_public = true LIMIT 1)
  AND step_order = 3
    );
