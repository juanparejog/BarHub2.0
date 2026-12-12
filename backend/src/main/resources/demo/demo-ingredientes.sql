-- Ingredientes de los productos de demostracion. DemoDataSeeder lo ejecuta solo si la carta aun no
-- tiene ningun ingrediente. Primero el catalogo (cada nombre una vez) y despues que lleva cada producto;
-- quitable TRUE: el cliente puede pedirlo sin ese ingrediente.
INSERT INTO ingredientes (nombre, estado, created_at, updated_at) SELECT v.nombre, 'DISPONIBLE', NOW(), NOW() FROM (
    SELECT 'Patata' AS nombre UNION ALL SELECT 'Huevo' UNION ALL SELECT 'Cebolla' UNION ALL SELECT 'Mayonesa'
    UNION ALL SELECT 'Zanahoria' UNION ALL SELECT 'Atún' UNION ALL SELECT 'Aceitunas' UNION ALL SELECT 'Patatas'
    UNION ALL SELECT 'Salsa brava' UNION ALL SELECT 'Alioli' UNION ALL SELECT 'Tomate' UNION ALL SELECT 'Pimiento'
    UNION ALL SELECT 'Pepino' UNION ALL SELECT 'Ajo' UNION ALL SELECT 'Calamar' UNION ALL SELECT 'Rebozado'
    UNION ALL SELECT 'Limón' UNION ALL SELECT 'Jamón' UNION ALL SELECT 'Bechamel' UNION ALL SELECT 'Ron'
    UNION ALL SELECT 'Hierbabuena' UNION ALL SELECT 'Lima' UNION ALL SELECT 'Azúcar' UNION ALL SELECT 'Soda'
    UNION ALL SELECT 'Pimientos de Padrón' UNION ALL SELECT 'Sal gorda'
) v WHERE NOT EXISTS (SELECT 1 FROM ingredientes i WHERE LOWER(i.nombre) = LOWER(v.nombre));
INSERT INTO producto_ingredientes (producto_id, orden, ingrediente_id, quitable) SELECT p.id, 0, i.id, FALSE FROM productos p, ingredientes i WHERE p.nombre = 'Tortilla' AND i.nombre = 'Patata';
INSERT INTO producto_ingredientes (producto_id, orden, ingrediente_id, quitable) SELECT p.id, 1, i.id, FALSE FROM productos p, ingredientes i WHERE p.nombre = 'Tortilla' AND i.nombre = 'Huevo';
INSERT INTO producto_ingredientes (producto_id, orden, ingrediente_id, quitable) SELECT p.id, 2, i.id, TRUE FROM productos p, ingredientes i WHERE p.nombre = 'Tortilla' AND i.nombre = 'Cebolla';
INSERT INTO producto_ingredientes (producto_id, orden, ingrediente_id, quitable) SELECT p.id, 0, i.id, FALSE FROM productos p, ingredientes i WHERE p.nombre = 'Ensaladilla Rusa' AND i.nombre = 'Patata';
INSERT INTO producto_ingredientes (producto_id, orden, ingrediente_id, quitable) SELECT p.id, 1, i.id, FALSE FROM productos p, ingredientes i WHERE p.nombre = 'Ensaladilla Rusa' AND i.nombre = 'Mayonesa';
INSERT INTO producto_ingredientes (producto_id, orden, ingrediente_id, quitable) SELECT p.id, 2, i.id, TRUE FROM productos p, ingredientes i WHERE p.nombre = 'Ensaladilla Rusa' AND i.nombre = 'Zanahoria';
INSERT INTO producto_ingredientes (producto_id, orden, ingrediente_id, quitable) SELECT p.id, 3, i.id, TRUE FROM productos p, ingredientes i WHERE p.nombre = 'Ensaladilla Rusa' AND i.nombre = 'Atún';
INSERT INTO producto_ingredientes (producto_id, orden, ingrediente_id, quitable) SELECT p.id, 4, i.id, TRUE FROM productos p, ingredientes i WHERE p.nombre = 'Ensaladilla Rusa' AND i.nombre = 'Aceitunas';
INSERT INTO producto_ingredientes (producto_id, orden, ingrediente_id, quitable) SELECT p.id, 0, i.id, FALSE FROM productos p, ingredientes i WHERE p.nombre = 'Patatas Bravas' AND i.nombre = 'Patatas';
INSERT INTO producto_ingredientes (producto_id, orden, ingrediente_id, quitable) SELECT p.id, 1, i.id, TRUE FROM productos p, ingredientes i WHERE p.nombre = 'Patatas Bravas' AND i.nombre = 'Salsa brava';
INSERT INTO producto_ingredientes (producto_id, orden, ingrediente_id, quitable) SELECT p.id, 2, i.id, TRUE FROM productos p, ingredientes i WHERE p.nombre = 'Patatas Bravas' AND i.nombre = 'Alioli';
INSERT INTO producto_ingredientes (producto_id, orden, ingrediente_id, quitable) SELECT p.id, 0, i.id, FALSE FROM productos p, ingredientes i WHERE p.nombre = 'Gazpacho' AND i.nombre = 'Tomate';
INSERT INTO producto_ingredientes (producto_id, orden, ingrediente_id, quitable) SELECT p.id, 1, i.id, TRUE FROM productos p, ingredientes i WHERE p.nombre = 'Gazpacho' AND i.nombre = 'Pimiento';
INSERT INTO producto_ingredientes (producto_id, orden, ingrediente_id, quitable) SELECT p.id, 2, i.id, TRUE FROM productos p, ingredientes i WHERE p.nombre = 'Gazpacho' AND i.nombre = 'Pepino';
INSERT INTO producto_ingredientes (producto_id, orden, ingrediente_id, quitable) SELECT p.id, 3, i.id, TRUE FROM productos p, ingredientes i WHERE p.nombre = 'Gazpacho' AND i.nombre = 'Ajo';
INSERT INTO producto_ingredientes (producto_id, orden, ingrediente_id, quitable) SELECT p.id, 4, i.id, TRUE FROM productos p, ingredientes i WHERE p.nombre = 'Gazpacho' AND i.nombre = 'Cebolla';
INSERT INTO producto_ingredientes (producto_id, orden, ingrediente_id, quitable) SELECT p.id, 0, i.id, FALSE FROM productos p, ingredientes i WHERE p.nombre = 'Calamares a la Romana' AND i.nombre = 'Calamar';
INSERT INTO producto_ingredientes (producto_id, orden, ingrediente_id, quitable) SELECT p.id, 1, i.id, FALSE FROM productos p, ingredientes i WHERE p.nombre = 'Calamares a la Romana' AND i.nombre = 'Rebozado';
INSERT INTO producto_ingredientes (producto_id, orden, ingrediente_id, quitable) SELECT p.id, 2, i.id, TRUE FROM productos p, ingredientes i WHERE p.nombre = 'Calamares a la Romana' AND i.nombre = 'Limón';
INSERT INTO producto_ingredientes (producto_id, orden, ingrediente_id, quitable) SELECT p.id, 0, i.id, FALSE FROM productos p, ingredientes i WHERE p.nombre = 'Croquetas' AND i.nombre = 'Jamón';
INSERT INTO producto_ingredientes (producto_id, orden, ingrediente_id, quitable) SELECT p.id, 1, i.id, FALSE FROM productos p, ingredientes i WHERE p.nombre = 'Croquetas' AND i.nombre = 'Bechamel';
INSERT INTO producto_ingredientes (producto_id, orden, ingrediente_id, quitable) SELECT p.id, 0, i.id, FALSE FROM productos p, ingredientes i WHERE p.nombre = 'Mojito' AND i.nombre = 'Ron';
INSERT INTO producto_ingredientes (producto_id, orden, ingrediente_id, quitable) SELECT p.id, 1, i.id, FALSE FROM productos p, ingredientes i WHERE p.nombre = 'Mojito' AND i.nombre = 'Hierbabuena';
INSERT INTO producto_ingredientes (producto_id, orden, ingrediente_id, quitable) SELECT p.id, 2, i.id, FALSE FROM productos p, ingredientes i WHERE p.nombre = 'Mojito' AND i.nombre = 'Lima';
INSERT INTO producto_ingredientes (producto_id, orden, ingrediente_id, quitable) SELECT p.id, 3, i.id, TRUE FROM productos p, ingredientes i WHERE p.nombre = 'Mojito' AND i.nombre = 'Azúcar';
INSERT INTO producto_ingredientes (producto_id, orden, ingrediente_id, quitable) SELECT p.id, 4, i.id, FALSE FROM productos p, ingredientes i WHERE p.nombre = 'Mojito' AND i.nombre = 'Soda';
INSERT INTO producto_ingredientes (producto_id, orden, ingrediente_id, quitable) SELECT p.id, 0, i.id, FALSE FROM productos p, ingredientes i WHERE p.nombre = 'Pimientos de Padrón' AND i.nombre = 'Pimientos de Padrón';
INSERT INTO producto_ingredientes (producto_id, orden, ingrediente_id, quitable) SELECT p.id, 1, i.id, TRUE FROM productos p, ingredientes i WHERE p.nombre = 'Pimientos de Padrón' AND i.nombre = 'Sal gorda';
