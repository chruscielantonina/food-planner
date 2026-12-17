-- Seed data for the tag table.
-- Meal time tags are used by the plan generator to match meals to slots;
-- diet tags describe meals; exclusion tags can be chosen as hard exclusions in the dietetic profile.
-- The script is idempotent: tags that already exist (in either language) are skipped.
INSERT INTO tag (id, name, name_en)
SELECT gen_random_uuid(), v.name, v.name_en
FROM (VALUES
          -- Meal time
          ('Śniadanie', 'breakfast'),
          ('Drugie śniadanie', 'second breakfast'),
          ('Obiad', 'lunch'),
          ('Przekąska', 'snack'),
          ('Kolacja', 'dinner'),
          -- Diet
          ('Wegetariańskie', 'vegetarian'),
          ('Wegańskie', 'vegan'),
          ('Wysokobiałkowe', 'high-protein'),
          ('Lekkostrawne', 'easily digestible'),
          -- Exclusion
          ('Mięso', 'meat'),
          ('Ryby', 'fish'),
          ('Nabiał', 'dairy'),
          ('Jaja', 'eggs'),
          ('Gluten', 'gluten'),
          ('Orzechy', 'nuts'),
          ('Soja', 'soy')
     ) AS v(name, name_en)
WHERE NOT EXISTS (
    SELECT 1 FROM tag t
    WHERE LOWER(t.name) = LOWER(v.name)
       OR LOWER(t.name_en) = LOWER(v.name_en)
);

-- Fill in English names for tags created before the name_en column existed
UPDATE tag t SET name_en = v.name_en
    FROM (VALUES
    ('Śniadanie', 'breakfast'),
    ('Drugie śniadanie', 'second breakfast'),
    ('Obiad', 'lunch'),
    ('Przekąska', 'snack'),
    ('Kolacja', 'dinner'),
    ('Wegetariańskie', 'vegetarian'),
    ('Wegańskie', 'vegan'),
    ('Wysokobiałkowe', 'high-protein'),
    ('Lekkostrawne', 'easily digestible'),
    ('Mięso', 'meat'),
    ('Ryby', 'fish'),
    ('Nabiał', 'dairy'),
    ('Jaja', 'eggs'),
    ('Gluten', 'gluten'),
    ('Orzechy', 'nuts'),
    ('Soja', 'soy')
    ) AS v(name, name_en)
WHERE LOWER(t.name) = LOWER(v.name) AND t.name_en IS NULL;
