-- Proveedores de demostracion. DemoDataSeeder lo ejecuta solo si aun no hay ningun proveedor. Correos
-- de example.com (dominio reservado para ejemplos) y sin telefono: desde una demo publica nadie puede
-- acabar mandando un WhatsApp a un numero real.
INSERT INTO proveedores (nombre, telefono, correo, notas, created_at, updated_at) VALUES
    ('Bebidas del Sur', NULL, 'pedidos@bebidas-del-sur.example.com', 'Reparte martes y viernes. Pedido mínimo 60 €', NOW(), NOW()),
    ('Huerta Vega', NULL, 'hola@huerta-vega.example.com', 'Fruta y verdura. Pedir antes de las 12:00 para el día siguiente', NOW(), NOW()),
    ('Mercado Central', NULL, 'puesto14@mercado-central.example.com', 'Pescado, carne y charcutería. Lunes cerrado', NOW(), NOW());

-- Quien trae cada ingrediente (los que no salen aqui, como la sal o el azucar, se compran sueltos)
UPDATE ingredientes SET proveedor_id = (SELECT id FROM proveedores WHERE nombre = 'Huerta Vega')
    WHERE proveedor_id IS NULL AND nombre IN ('Patata', 'Patatas', 'Cebolla', 'Zanahoria', 'Tomate', 'Pimiento', 'Pepino',
        'Ajo', 'Limón', 'Lima', 'Hierbabuena', 'Pimientos de Padrón');
UPDATE ingredientes SET proveedor_id = (SELECT id FROM proveedores WHERE nombre = 'Mercado Central')
    WHERE proveedor_id IS NULL AND nombre IN ('Huevo', 'Atún', 'Calamar', 'Jamón');
UPDATE ingredientes SET proveedor_id = (SELECT id FROM proveedores WHERE nombre = 'Bebidas del Sur')
    WHERE proveedor_id IS NULL AND nombre IN ('Ron', 'Soda');

-- Bebidas embotelladas con sus unidades (solo cuentan con «Stock de productos» encendido) y su
-- proveedor. El tercio queda por debajo del minimo y la hierbabuena, en «Queda poco», para que la lista
-- de la compra tenga algo que enseñar.
UPDATE productos SET stock = 24, stock_minimo = 12, proveedor_id = (SELECT id FROM proveedores WHERE nombre = 'Bebidas del Sur')
    WHERE stock IS NULL AND proveedor_id IS NULL AND nombre IN ('Agua Mineral', 'Coca Cola', 'Nestea');
UPDATE productos SET stock = 8, stock_minimo = 12, proveedor_id = (SELECT id FROM proveedores WHERE nombre = 'Bebidas del Sur')
    WHERE stock IS NULL AND proveedor_id IS NULL AND nombre = 'Tercio';
UPDATE productos SET stock = 18, stock_minimo = 6, proveedor_id = (SELECT id FROM proveedores WHERE nombre = 'Bebidas del Sur')
    WHERE stock IS NULL AND proveedor_id IS NULL AND nombre = 'Tercio sin alcohol';
UPDATE ingredientes SET estado = 'QUEDA_POCO' WHERE nombre = 'Hierbabuena' AND estado = 'DISPONIBLE';
