CREATE DATABASE servifarmaBD;
USE servifarmaBD;

CREATE TABLE roles (
    id INT AUTO_INCREMENT PRIMARY KEY,
    nombre VARCHAR(50) NOT NULL UNIQUE,
    descripcion VARCHAR(150),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE usuarios (
    id INT AUTO_INCREMENT PRIMARY KEY,
    rol_id INT NOT NULL,
    nombre_completo VARCHAR(100) NOT NULL,
    usuario VARCHAR(50) NOT NULL UNIQUE,
    contrasena VARCHAR(255) NOT NULL,
    activo BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (rol_id) REFERENCES roles(id) ON DELETE RESTRICT
);

CREATE TABLE parametros_sistema (
    id INT AUTO_INCREMENT PRIMARY KEY,
    clave VARCHAR(50) NOT NULL UNIQUE,
    valor VARCHAR(100) NOT NULL,
    descripcion VARCHAR(200),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE fabricantes (
    id INT AUTO_INCREMENT PRIMARY KEY,
    nombre VARCHAR(150) NOT NULL,
    contacto VARCHAR(100),
    telefono VARCHAR(20),
    email VARCHAR(100),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE categorias (
    id INT AUTO_INCREMENT PRIMARY KEY,
    nombre VARCHAR(80) NOT NULL UNIQUE,
    descripcion VARCHAR(200),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE proveedores (
    id INT AUTO_INCREMENT PRIMARY KEY,
    ruc VARCHAR(11) NOT NULL UNIQUE,
    razon_social VARCHAR(150) NOT NULL,
    direccion VARCHAR(200),
    telefono VARCHAR(20),
    email VARCHAR(100),
    contacto VARCHAR(100),
    region VARCHAR(50),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE productos (
    id INT AUTO_INCREMENT PRIMARY KEY,
    fabricante_id INT NULL,
    categoria_id INT NULL,
    nombre VARCHAR(200) NOT NULL,
    codigo_barras VARCHAR(50) UNIQUE,
    principio_activo VARCHAR(150),
    imagen VARCHAR(255),
    es_generico BOOLEAN DEFAULT FALSE,
    producto_generico_id INT NULL,
    precio_venta_actual DECIMAL(10,2) NOT NULL,
    stock_minimo INT NOT NULL DEFAULT 5,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (fabricante_id) REFERENCES fabricantes(id) ON DELETE SET NULL,
    FOREIGN KEY (categoria_id) REFERENCES categorias(id) ON DELETE SET NULL,
    FOREIGN KEY (producto_generico_id) REFERENCES productos(id) ON DELETE SET NULL
);

CREATE TABLE clientes (
    id INT AUTO_INCREMENT PRIMARY KEY,
    nombre VARCHAR(100) NOT NULL,
    documento_tipo ENUM('DNI', 'RUC', 'Pasaporte') NOT NULL,
    documento_numero VARCHAR(20) NOT NULL UNIQUE,
    telefono VARCHAR(20),
    direccion VARCHAR(150),
    email VARCHAR(100),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE lotes (
    id INT AUTO_INCREMENT PRIMARY KEY,
    producto_id INT NOT NULL,
    proveedor_id INT NOT NULL,
    lote VARCHAR(50) NOT NULL,
    fecha_ingreso DATE NOT NULL,
    fecha_vencimiento DATE NOT NULL,
    cantidad INT NOT NULL CHECK (cantidad >= 0),
    precio_compra DECIMAL(10,2) NOT NULL,
    precio_venta DECIMAL(10,2) NOT NULL,
    estado ENUM('activo', 'deteriorado', 'vencido', 'agotado') DEFAULT 'activo',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (producto_id) REFERENCES productos(id) ON DELETE RESTRICT,
    FOREIGN KEY (proveedor_id) REFERENCES proveedores(id) ON DELETE RESTRICT
);

CREATE TABLE movimientos_stock (
    id INT AUTO_INCREMENT PRIMARY KEY,
    lote_id INT NOT NULL,
    usuario_id INT NOT NULL,
    tipo_movimiento ENUM('compra', 'venta', 'ajuste', 'merma') NOT NULL,
    cantidad INT NOT NULL,
    costo_unitario DECIMAL(10,2) NULL,
    fecha DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    observacion VARCHAR(255),
    referencia_id INT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (lote_id) REFERENCES lotes(id) ON DELETE RESTRICT,
    FOREIGN KEY (usuario_id) REFERENCES usuarios(id) ON DELETE RESTRICT
);
CREATE TABLE caja (
    id INT AUTO_INCREMENT PRIMARY KEY,
    fecha_apertura DATETIME NOT NULL,
    fecha_cierre DATETIME NULL,
    monto_apertura DECIMAL(10,2) NOT NULL,
    monto_cierre_declarado DECIMAL(10,2) NULL,
    usuario_apertura_id INT NOT NULL,
    usuario_cierre_id INT NULL,
    estado ENUM('abierta', 'cerrada') DEFAULT 'abierta',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (usuario_apertura_id) REFERENCES usuarios(id) ON DELETE RESTRICT,
    FOREIGN KEY (usuario_cierre_id) REFERENCES usuarios(id) ON DELETE RESTRICT
);
CREATE TABLE ventas (
    id INT AUTO_INCREMENT PRIMARY KEY,
    fecha DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    usuario_id INT NOT NULL,
    cliente_id INT NULL,
    total DECIMAL(10,2) NOT NULL,
    medio_pago ENUM('efectivo', 'tarjeta', 'transferencia', 'yape') NOT NULL,
    codigo_autorizacion VARCHAR(50) NULL,
    caja_id INT NOT NULL,
    estado ENUM('completada', 'anulada') DEFAULT 'completada',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (usuario_id) REFERENCES usuarios(id) ON DELETE RESTRICT,
    FOREIGN KEY (cliente_id) REFERENCES clientes(id) ON DELETE SET NULL,
    FOREIGN KEY (caja_id) REFERENCES caja(id) ON DELETE RESTRICT
);
CREATE TABLE detalle_ventas (
    id INT AUTO_INCREMENT PRIMARY KEY,
    venta_id INT NOT NULL,
    lote_id INT NOT NULL,
    cantidad INT NOT NULL CHECK (cantidad > 0),
    precio_unitario_venta DECIMAL(10,2) NOT NULL,
    precio_compra_unitario DECIMAL(10,2) NOT NULL,
    subtotal DECIMAL(10,2) GENERATED ALWAYS AS (cantidad * precio_unitario_venta) STORED,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (venta_id) REFERENCES ventas(id) ON DELETE CASCADE,
    FOREIGN KEY (lote_id) REFERENCES lotes(id) ON DELETE RESTRICT
);
CREATE TABLE demanda_insatisfecha (
    id INT AUTO_INCREMENT PRIMARY KEY,
    producto_solicitado VARCHAR(200) NOT NULL,
    fecha DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    cliente_documento VARCHAR(20) NULL,
    usuario_id INT NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (usuario_id) REFERENCES usuarios(id) ON DELETE RESTRICT
);
CREATE TABLE bitacora_comunicacion (
    id INT AUTO_INCREMENT PRIMARY KEY,
    usuario_id INT NOT NULL,
    fecha_hora DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    mensaje TEXT NOT NULL,
    tipo ENUM('novedad', 'recordatorio', 'incidencia') DEFAULT 'novedad',
    leido BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (usuario_id) REFERENCES usuarios(id) ON DELETE RESTRICT
);
-- Productos y lotes
CREATE INDEX idx_productos_nombre ON productos(nombre);
CREATE INDEX idx_productos_codigo ON productos(codigo_barras);
CREATE INDEX idx_lotes_producto ON lotes(producto_id);
CREATE INDEX idx_lotes_vencimiento ON lotes(fecha_vencimiento);
CREATE INDEX idx_lotes_estado ON lotes(estado);
-- Ventas y detalles
CREATE INDEX idx_ventas_fecha ON ventas(fecha);
CREATE INDEX idx_ventas_caja ON ventas(caja_id);
CREATE INDEX idx_ventas_cliente ON ventas(cliente_id);
CREATE INDEX idx_detalle_venta ON detalle_ventas(venta_id);
CREATE INDEX idx_detalle_lote ON detalle_ventas(lote_id);
-- Movimientos y auditoría
CREATE INDEX idx_movimientos_lote ON movimientos_stock(lote_id);
CREATE INDEX idx_movimientos_fecha ON movimientos_stock(fecha);
CREATE INDEX idx_movimientos_tipo ON movimientos_stock(tipo_movimiento);
-- Demanda y bitácora
CREATE INDEX idx_demanda_fecha ON demanda_insatisfecha(fecha);
CREATE INDEX idx_bitacora_fecha ON bitacora_comunicacion(fecha_hora);

ALTER TABLE usuarios 
ADD COLUMN intentos_fallidos INT DEFAULT 0,
ADD COLUMN bloqueado_hasta DATETIME,
ADD COLUMN ultimo_acceso DATETIME;

CREATE TABLE tokens_invalidados (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    token VARCHAR(500) NOT NULL UNIQUE,
    usuario_id INT NOT NULL,
    fecha_invalidacion DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (usuario_id) REFERENCES usuarios(id) ON DELETE CASCADE
);

CREATE TABLE sesion_usuario (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    activa BOOLEAN DEFAULT TRUE,
    dispositivo VARCHAR(255),
    fecha_expiracion DATETIME,
    fecha_inicio DATETIME DEFAULT CURRENT_TIMESTAMP,
    ip VARCHAR(45),
    refresh_token VARCHAR(500),
    token TEXT,
    ultima_actividad DATETIME DEFAULT CURRENT_TIMESTAMP,
    usuario_id INT NOT NULL,
    FOREIGN KEY (usuario_id) REFERENCES usuarios(id) ON DELETE CASCADE,
    INDEX idx_token (token(100)),
    INDEX idx_usuario_activa (usuario_id, activa)
);

INSERT INTO roles (nombre, descripcion) VALUES
('admin', 'Administrador del sistema con acceso total'),
('vendedor', 'Personal de atención al público con acceso restringido');



-- ============================================================
-- ADMINISTRADOR
-- ============================================================
INSERT INTO usuarios (rol_id, nombre_completo, usuario, contrasena, activo)
SELECT 
    r.id,
    'Administrador del Sistema',
    'admin',
    '$2a$12$3vY0DqkUjYMPr4s.RrG5e4ZD0ELikY3g5o.0o2oNwZ.S8o2s2g8aK', -- remplazar con tu hasmapp para tu contraseña de administrador
    TRUE
FROM roles r
WHERE r.nombre = 'admin'
AND NOT EXISTS (SELECT 1 FROM usuarios WHERE usuario = 'admin');

-- VENDEDOR
INSERT INTO usuarios (rol_id, nombre_completo, usuario, contrasena, activo)
SELECT 
    r.id,
    'Vendedor de Mostrador',
    'vendedor',
    '$2a$12$XnL6/d6ho0M4d46mAoSlHueSo2Bdm0ssLbC2I7CGMkuSCMQoPmc9m', -- remplazar con tu hasmapp coon tu contraseña para vendedor
    TRUE
FROM roles r
WHERE r.nombre = 'vendedor'
AND NOT EXISTS (SELECT 1 FROM usuarios WHERE usuario = 'vendedor');

INSERT INTO parametros_sistema (clave, valor, descripcion) VALUES
('smtp.host', 'smtp.gmail.com', 'Servidor SMTP para envío de correos'),
('smtp.port', '587', 'Puerto SMTP'),
('smtp.username', '${SMTP_USERNAME}', 'Usuario SMTP (correo de farmacia)'), 
('smtp.password', '${SMTP_PASSWORD}', 'Contraseña SMTP (configurar en variable de entorno)'),
('smtp.auth', 'true', 'Autenticación SMTP'),
('smtp.starttls', 'true', 'Habilitar STARTTLS');




-- =====================================================================
-- SCRIPT DE ACTUALIZACIÓN PARA RF31 (Compras y recepción de lotes)
-- =====================================================================

-- 1. Agregar la columna numero_factura a la tabla lotes.
-- Se coloca después de 'lote' para mantener el orden lógico.
-- Se permite NULL porque los lotes antiguos no tienen factura registrada.
ALTER TABLE lotes 
ADD COLUMN numero_factura VARCHAR(50) NULL AFTER lote;

-- 2. Crear un índice único compuesto (proveedor_id + numero_factura).
-- Esto garantiza a nivel de Base de Datos que no se pueda registrar 
-- la misma factura dos veces para el mismo proveedor.
-- NOTA RF31: la unicidad de factura por proveedor se valida en el servicio
-- (OrdenCompraService/LoteService). El índice uk_proveedor_factura se crea
-- de forma condicional al final del script, sin DROP INDEX.

-- =====================================================================
-- FIN DEL SCRIPT
-- =====================================================================

DESCRIBE lotes;

-- ============================================================
-- MODIFICACIÓN PARA LA TAREA T7 (AUDITORÍA)
-- ============================================================

USE servifarmaBD;

-- Modificamos la columna 'tipo' para agregar el valor 'auditoria'
ALTER TABLE bitacora_comunicacion 
MODIFY COLUMN tipo ENUM('novedad', 'recordatorio', 'incidencia', 'auditoria') DEFAULT 'novedad';

SELECT * FROM bitacora_comunicacion ORDER BY id DESC LIMIT 5;


-- ---------------------

-- Crear tabla de Órdenes de Compra
CREATE TABLE ordenes_compra (
    id INT AUTO_INCREMENT PRIMARY KEY,
    proveedor_id INT NOT NULL,
    usuario_id INT NOT NULL, -- Quién aprobó/generó la orden
    fecha_creacion DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    estado ENUM('pendiente', 'recibida', 'anulada') DEFAULT 'pendiente',
    total DECIMAL(10,2) NOT NULL,
    FOREIGN KEY (proveedor_id) REFERENCES proveedores(id),
    FOREIGN KEY (usuario_id) REFERENCES usuarios(id)
);

-- Crear tabla de Detalle de Orden de Compra
CREATE TABLE detalle_ordenes_compra (
    id INT AUTO_INCREMENT PRIMARY KEY,
    orden_compra_id INT NOT NULL,
    producto_id INT NOT NULL,
    cantidad_solicitada INT NOT NULL,
    precio_compra_estimado DECIMAL(10,2) NOT NULL,
    FOREIGN KEY (orden_compra_id) REFERENCES ordenes_compra(id) ON DELETE CASCADE,
    FOREIGN KEY (producto_id) REFERENCES productos(id)
);


select * from ordenes_compra;
-- ---------------------------------

SELECT id, estado FROM ordenes_compra;

ALTER TABLE ordenes_compra
  MODIFY COLUMN estado ENUM('pendiente','borrador','enviada','recibida','anulada') NOT NULL DEFAULT 'borrador';

UPDATE ordenes_compra SET estado = 'borrador' WHERE estado = 'pendiente';

UPDATE ordenes_compra SET estado = 'borrador' WHERE id > 0;

SELECT id, estado FROM ordenes_compra;

ALTER TABLE ordenes_compra
  MODIFY COLUMN estado ENUM('borrador','enviada','recibida','anulada') NOT NULL DEFAULT 'borrador';



-- detalle_ventas(created_at): filtros/reportes por fecha de detalle de venta
CREATE INDEX idx_detalle_ventas_created_at ON detalle_ventas(created_at);

-- ventas(usuario_id): consultas por usuario/cajero
CREATE INDEX idx_ventas_usuario_id ON ventas(usuario_id);

-- ventas(estado): filtros por estado de venta
CREATE INDEX idx_ventas_estado ON ventas(estado);

-- ventas(medio_pago): reportes/estadisticas por medio de pago
CREATE INDEX idx_ventas_medio_pago ON ventas(medio_pago);

-- movimientos_stock(usuario_id): auditoria/consultas por usuario
CREATE INDEX idx_movimientos_stock_usuario_id ON movimientos_stock(usuario_id);

-- lotes(producto_id, estado, fecha_vencimiento): stock activo y FEFO por producto
CREATE INDEX idx_lotes_producto_estado_vencimiento ON lotes(producto_id, estado, fecha_vencimiento);

-- lotes(estado, fecha_vencimiento): alertas de vencimiento y barridos por estado/fecha
-- Nota: existe idx_lotes_vencimiento(fecha_vencimiento); este indice compuesto
-- cubre consultas que filtran primero por estado y luego por rango de fecha.
CREATE INDEX idx_lotes_estado_vencimiento ON lotes(estado, fecha_vencimiento);



CREATE TABLE devoluciones (
    id INT AUTO_INCREMENT PRIMARY KEY,
    venta_id INT NOT NULL,
    fecha DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    tipo ENUM('devolucion', 'anulacion') NOT NULL,
    motivo VARCHAR(255) NOT NULL,
    monto_devuelto DECIMAL(10,2) NOT NULL,
    usuario_solicitante_id INT NOT NULL,
    usuario_autorizador_id INT NULL,
    fecha_autorizacion DATETIME NULL,
    estado ENUM('pendiente', 'aprobada', 'rechazada') NOT NULL DEFAULT 'pendiente',
    observacion VARCHAR(255) NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (venta_id) REFERENCES ventas(id) ON DELETE RESTRICT,
    FOREIGN KEY (usuario_solicitante_id) REFERENCES usuarios(id) ON DELETE RESTRICT,
    FOREIGN KEY (usuario_autorizador_id) REFERENCES usuarios(id) ON DELETE RESTRICT
);

CREATE TABLE detalle_devoluciones (
    id INT AUTO_INCREMENT PRIMARY KEY,
    devolucion_id INT NOT NULL,
    detalle_venta_id INT NOT NULL,
    lote_id INT NOT NULL,
    cantidad INT NOT NULL CHECK (cantidad > 0),
    estado_producto ENUM('apto', 'danado', 'vencido') NOT NULL,
    monto_devuelto DECIMAL(10,2) NOT NULL,
    reponer_stock BOOLEAN NOT NULL DEFAULT FALSE,
    observacion VARCHAR(255) NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (devolucion_id) REFERENCES devoluciones(id) ON DELETE CASCADE,
    FOREIGN KEY (detalle_venta_id) REFERENCES detalle_ventas(id) ON DELETE RESTRICT,
    FOREIGN KEY (lote_id) REFERENCES lotes(id) ON DELETE RESTRICT
);

CREATE TABLE movimientos_caja (
    id INT AUTO_INCREMENT PRIMARY KEY,
    caja_id INT NOT NULL,
    usuario_id INT NOT NULL,
    fecha DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    tipo_movimiento ENUM('apertura', 'venta', 'devolucion', 'anulacion', 'ajuste', 'cierre') NOT NULL,
    monto DECIMAL(10,2) NOT NULL,
    descripcion VARCHAR(255) NULL,
    referencia_id INT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (caja_id) REFERENCES caja(id) ON DELETE RESTRICT,
    FOREIGN KEY (usuario_id) REFERENCES usuarios(id) ON DELETE RESTRICT
);

ALTER TABLE detalle_ventas
  ADD COLUMN cantidad_devuelta INT NOT NULL DEFAULT 0 AFTER cantidad;

ALTER TABLE movimientos_stock
  ADD COLUMN devolucion_id INT NULL AFTER referencia_id,
  MODIFY COLUMN tipo_movimiento ENUM('compra', 'venta', 'ajuste', 'merma', 'devolucion') NOT NULL,
  ADD CONSTRAINT fk_movimientos_stock_devolucion
    FOREIGN KEY (devolucion_id) REFERENCES devoluciones(id) ON DELETE RESTRICT;

CREATE INDEX idx_devoluciones_venta_id ON devoluciones(venta_id);
CREATE INDEX idx_devoluciones_estado ON devoluciones(estado);
CREATE INDEX idx_devoluciones_fecha ON devoluciones(fecha);
CREATE INDEX idx_detalle_devoluciones_devolucion_id ON detalle_devoluciones(devolucion_id);
CREATE INDEX idx_detalle_devoluciones_detalle_venta_id ON detalle_devoluciones(detalle_venta_id);
CREATE INDEX idx_detalle_devoluciones_lote_id ON detalle_devoluciones(lote_id);
CREATE INDEX idx_movimientos_caja_caja_id ON movimientos_caja(caja_id);
CREATE INDEX idx_movimientos_caja_fecha ON movimientos_caja(fecha);
CREATE INDEX idx_movimientos_caja_tipo ON movimientos_caja(tipo_movimiento);
CREATE INDEX idx_movimientos_caja_referencia_id ON movimientos_caja(referencia_id);
CREATE INDEX idx_movimientos_stock_devolucion_id ON movimientos_stock(devolucion_id);

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'dias_limite_devolucion', '7', 'Plazo maximo en dias para aceptar devoluciones (RF32)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'dias_limite_devolucion');

-- ============================================================
-- RF34: Bitacora de auditoria de acciones criticas (inmutable)
-- Solo insercion y consulta desde la aplicacion. La unica
-- eliminacion permitida es la purga automatica por retencion
-- (parametro auditoria_retencion_anios).
-- ============================================================
CREATE TABLE auditoria_evento (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  usuario_id INT NULL,
  usuario_nombre VARCHAR(100) NULL,
  fecha_hora DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  ip VARCHAR(45) NULL,
  dispositivo VARCHAR(255) NULL,
  modulo VARCHAR(50) NULL,
  accion VARCHAR(40) NOT NULL,
  descripcion VARCHAR(500) NULL,
  valor_anterior TEXT NULL,
  valor_nuevo TEXT NULL,
  referencia VARCHAR(100) NULL
);

CREATE INDEX idx_auditoria_evento_fecha ON auditoria_evento(fecha_hora);
CREATE INDEX idx_auditoria_evento_usuario ON auditoria_evento(usuario_id);
CREATE INDEX idx_auditoria_evento_accion ON auditoria_evento(accion);

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'auditoria_retencion_anios', '5', 'Anios minimos de retencion de la bitacora de auditoria (RF34)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'auditoria_retencion_anios');

-- ============================================================
-- UNIFICACIÓN DE AUDITORÍA (RF34)
-- La bitácora de comunicaciones queda solo para mensajes
-- manuales. Los eventos automáticos de catálogo se registran
-- en auditoria_evento.
-- ============================================================
DELETE FROM bitacora_comunicacion WHERE tipo = 'auditoria';

ALTER TABLE bitacora_comunicacion
MODIFY COLUMN tipo ENUM('novedad', 'recordatorio', 'incidencia') DEFAULT 'novedad';

-- ============================================================
-- RF31: REGISTRO DE COMPRAS Y RECEPCION DE LOTES (2026-05)
-- Script idempotente para BD ya creadas. No toca seguridad.
-- Re-ejecutable: comprueba existencia antes de cada cambio.
-- ============================================================

-- ordenes_compra: numero de factura/guia
SET @c = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'ordenes_compra' AND COLUMN_NAME = 'numero_factura');
SET @sql = IF(@c = 0, 'ALTER TABLE ordenes_compra ADD COLUMN numero_factura VARCHAR(50) NULL', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- indice no unico para consulta por proveedor+factura (unicidad validada en servicio)
SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'ordenes_compra' AND INDEX_NAME = 'idx_ordenes_compra_proveedor_factura');
SET @sql = IF(@i = 0, 'CREATE INDEX idx_ordenes_compra_proveedor_factura ON ordenes_compra(proveedor_id, numero_factura)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- detalle_ordenes_compra: datos de recepcion por linea
SET @c = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'detalle_ordenes_compra' AND COLUMN_NAME = 'lote');
SET @sql = IF(@c = 0, 'ALTER TABLE detalle_ordenes_compra ADD COLUMN lote VARCHAR(50) NULL', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @c = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'detalle_ordenes_compra' AND COLUMN_NAME = 'fecha_vencimiento');
SET @sql = IF(@c = 0, 'ALTER TABLE detalle_ordenes_compra ADD COLUMN fecha_vencimiento DATE NULL', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @c = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'detalle_ordenes_compra' AND COLUMN_NAME = 'cantidad_recibida');
SET @sql = IF(@c = 0, 'ALTER TABLE detalle_ordenes_compra ADD COLUMN cantidad_recibida INT NOT NULL DEFAULT 0', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- tabla historial de costos por producto/proveedor/lote (RF31)
-- alineada con entidad HistorialCosto (producto, proveedor, ordenCompra, numeroFactura, lote, costoUnitario, cantidad, fecha, createdAt)
CREATE TABLE IF NOT EXISTS historial_costos (
    id              INT AUTO_INCREMENT PRIMARY KEY,
    producto_id     INT            NOT NULL,
    proveedor_id    INT            NOT NULL,
    orden_compra_id INT            NULL,
    numero_factura  VARCHAR(50)    NULL,
    lote            VARCHAR(50)    NULL,
    costo_unitario  DECIMAL(10,2)  NOT NULL,
    cantidad        INT            NOT NULL,
    fecha           DATETIME       NOT NULL,
    created_at      DATETIME       NULL,
    CONSTRAINT fk_hc_producto  FOREIGN KEY (producto_id)     REFERENCES productos(id),
    CONSTRAINT fk_hc_proveedor FOREIGN KEY (proveedor_id)    REFERENCES proveedores(id),
    CONSTRAINT fk_hc_orden     FOREIGN KEY (orden_compra_id) REFERENCES ordenes_compra(id)
);

-- si la tabla ya existia con estructura parcial, asegurar columnas de la entidad (idempotente)
SET @c = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'historial_costos' AND COLUMN_NAME = 'cantidad');
SET @sql = IF(@c = 0, 'ALTER TABLE historial_costos ADD COLUMN cantidad INT NOT NULL DEFAULT 0', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @c = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'historial_costos' AND COLUMN_NAME = 'lote');
SET @sql = IF(@c = 0, 'ALTER TABLE historial_costos ADD COLUMN lote VARCHAR(50) NULL', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @c = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'historial_costos' AND COLUMN_NAME = 'created_at');
SET @sql = IF(@c = 0, 'ALTER TABLE historial_costos ADD COLUMN created_at DATETIME NULL', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @c = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'historial_costos' AND COLUMN_NAME = 'orden_compra_id');
SET @sql = IF(@c = 0, 'ALTER TABLE historial_costos ADD COLUMN orden_compra_id INT NULL', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @c = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'historial_costos' AND COLUMN_NAME = 'numero_factura');
SET @sql = IF(@c = 0, 'ALTER TABLE historial_costos ADD COLUMN numero_factura VARCHAR(50) NULL', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- parametro de negocio: meses minimos de vigencia de lote
INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'meses_minimos_vencimiento_lote', '6', 'Meses minimos de vigencia de un lote antes de su vencimiento (RF31)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'meses_minimos_vencimiento_lote');

-- uk_proveedor_factura en lotes: NO se elimina por DROP INDEX (Error 1553 si la FK lo necesita).
-- Se crea solo si no existe; la unicidad real la valida el servicio (LoteServiceImpl).
SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'lotes' AND INDEX_NAME = 'uk_proveedor_factura');
SET @sql = IF(@i = 0,
    'ALTER TABLE lotes ADD CONSTRAINT uk_proveedor_factura UNIQUE (proveedor_id, numero_factura)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @c = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'detalle_ordenes_compra' AND COLUMN_NAME = 'precio_venta');
SET @sql = IF(@c = 0, 'ALTER TABLE detalle_ordenes_compra ADD COLUMN precio_venta DECIMAL(10,2) NULL', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @c = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'lotes'
            AND COLUMN_NAME = 'proveedor_id' AND IS_NULLABLE = 'NO');
SET @sql = IF(@c > 0, 'ALTER TABLE lotes MODIFY COLUMN proveedor_id INT NULL', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ============================================================
-- RF15: REPORTE DE ROTACION Y PERMANENCIA DE PRODUCTOS
-- Script idempotente para BD ya creadas. No elimina indices existentes.
-- ============================================================

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'rf15_dias_sin_ventas_baja', '90', 'Dias sin ventas para clasificar la rotacion como Baja (RF15)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'rf15_dias_sin_ventas_baja');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'rf15_corte_rotacion_alta_unidades_dia', '5', 'Unidades vendidas por dia para rotacion Alta (RF15)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'rf15_corte_rotacion_alta_unidades_dia');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'rf15_corte_rotacion_media_unidades_dia', '1', 'Unidades vendidas por dia para rotacion Media (RF15)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'rf15_corte_rotacion_media_unidades_dia');

-- productos(categoria_id): filtro por categoria del reporte
SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'productos' AND INDEX_NAME = 'idx_productos_categoria_id');
SET @sql = IF(@i = 0, 'CREATE INDEX idx_productos_categoria_id ON productos(categoria_id)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ventas(fecha, estado): rango de fechas y solo ventas completadas
SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'ventas' AND INDEX_NAME = 'idx_ventas_fecha_estado');
SET @sql = IF(@i = 0, 'CREATE INDEX idx_ventas_fecha_estado ON ventas(fecha, estado)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- detalle_ventas(venta_id, lote_id, cantidad): agregacion del reporte sin consultar la tabla
SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'detalle_ventas'
            AND INDEX_NAME = 'idx_detalle_ventas_venta_lote_cantidad');
SET @sql = IF(@i = 0,
    'CREATE INDEX idx_detalle_ventas_venta_lote_cantidad ON detalle_ventas(venta_id, lote_id, cantidad)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- detalle_ventas(lote_id, venta_id, cantidad): acceso por lote desde la agregación RF15
SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'detalle_ventas'
            AND INDEX_NAME = 'idx_detalle_ventas_lote_venta_cantidad');
SET @sql = IF(@i = 0,
    'CREATE INDEX idx_detalle_ventas_lote_venta_cantidad ON detalle_ventas(lote_id, venta_id, cantidad)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Estadísticas: rango de fechas, estado y total cubiertos por el resumen y las series
SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'ventas'
            AND INDEX_NAME = 'idx_estadisticas_ventas_fecha_estado_total');
SET @sql = IF(@i = 0,
    'CREATE INDEX idx_estadisticas_ventas_fecha_estado_total ON ventas(fecha, estado, total)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Estadísticas: agrupación por vendedor dentro del rango de fechas
SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'ventas'
            AND INDEX_NAME = 'idx_estadisticas_ventas_usuario_fecha_estado_total');
SET @sql = IF(@i = 0,
    'CREATE INDEX idx_estadisticas_ventas_usuario_fecha_estado_total ON ventas(usuario_id, fecha, estado, total)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Estadísticas: unidades e ingresos por producto/categoría sin leer la fila completa
SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'detalle_ventas'
            AND INDEX_NAME = 'idx_estadisticas_detalle_venta_lote_cantidad_precio');
SET @sql = IF(@i = 0,
    'CREATE INDEX idx_estadisticas_detalle_venta_lote_cantidad_precio ON detalle_ventas(venta_id, lote_id, cantidad, precio_unitario_venta)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

CREATE TABLE IF NOT EXISTS sugerencias_reposicion (
  id INT AUTO_INCREMENT PRIMARY KEY,
  producto_id INT NOT NULL,
  fecha DATE NOT NULL,
  cantidad_sugerida INT NOT NULL,
  cantidad_editada INT NOT NULL,
  proveedor_sugerido_id INT NULL,
  proveedor_id INT NULL,
  estado VARCHAR(20) NOT NULL DEFAULT 'PENDIENTE',
  stock_actual INT NOT NULL,
  stock_minimo INT NOT NULL,
  ventas_90_dias BIGINT NOT NULL,
  promedio_diario DOUBLE NOT NULL,
  precio_estimado DECIMAL(10,2) NULL,
  creado_en DATETIME NOT NULL,
  actualizado_en DATETIME NOT NULL,
  usuario_edicion_id INT NULL,
  fecha_edicion DATETIME NULL,
  usuario_aprobacion_id INT NULL,
  fecha_aprobacion DATETIME NULL,
  CONSTRAINT uk_sugerencia_reposicion_fecha_producto UNIQUE (fecha, producto_id),
  CONSTRAINT fk_sr_producto FOREIGN KEY (producto_id) REFERENCES productos(id) ON DELETE CASCADE,
  CONSTRAINT fk_sr_proveedor_sugerido FOREIGN KEY (proveedor_sugerido_id) REFERENCES proveedores(id) ON DELETE SET NULL,
  CONSTRAINT fk_sr_proveedor FOREIGN KEY (proveedor_id) REFERENCES proveedores(id) ON DELETE SET NULL,
  CONSTRAINT fk_sr_usuario_edicion FOREIGN KEY (usuario_edicion_id) REFERENCES usuarios(id) ON DELETE SET NULL,
  CONSTRAINT fk_sr_usuario_aprobacion FOREIGN KEY (usuario_aprobacion_id) REFERENCES usuarios(id) ON DELETE SET NULL
) ENGINE=InnoDB;

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'dias_periodo_demanda_reposicion', '90', 'Dias considerados para la demanda diaria de reposicion sugerida (RF18)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'dias_periodo_demanda_reposicion');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'dias_entrega_proveedor', '7', 'Dias de entrega del proveedor usados en reposicion sugerida (RF18)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'dias_entrega_proveedor');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'margen_seguridad_reposicion', '7', 'Dias de margen de seguridad usados en reposicion sugerida (RF18)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'margen_seguridad_reposicion');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'hora_generacion_reposicion', '06:00', 'Hora de generacion diaria de reposicion sugerida en America/Lima (RF18)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'hora_generacion_reposicion');

SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sugerencias_reposicion'
            AND INDEX_NAME = 'idx_sr_estado');
SET @sql = IF(@i = 0, 'CREATE INDEX idx_sr_estado ON sugerencias_reposicion(estado)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sugerencias_reposicion'
            AND INDEX_NAME = 'idx_sr_proveedor_estado');
SET @sql = IF(@i = 0, 'CREATE INDEX idx_sr_proveedor_estado ON sugerencias_reposicion(proveedor_id, estado)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sugerencias_reposicion'
            AND INDEX_NAME = 'idx_sr_producto_fecha');
SET @sql = IF(@i = 0, 'CREATE INDEX idx_sr_producto_fecha ON sugerencias_reposicion(producto_id, fecha)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ============================================================
-- RF35: PAGOS DE VENTA (venta_pagos) Y PASARELA DE PAGOS SIMULADA
-- Script idempotente para BD nuevas y ya creadas.
-- ============================================================

CREATE TABLE IF NOT EXISTS venta_pagos (
    id INT AUTO_INCREMENT PRIMARY KEY,
    venta_id INT NULL,
    carrito_id VARCHAR(100) NULL,
    medio_pago ENUM('efectivo', 'tarjeta', 'transferencia', 'yape') NOT NULL,
    monto DECIMAL(10,2) NOT NULL,
    estado ENUM('PENDIENTE', 'CONFIRMADO', 'RECHAZADO', 'EXPIRADO') NOT NULL DEFAULT 'PENDIENTE',
    es_simulado BOOLEAN NOT NULL DEFAULT FALSE,
    codigo_operacion VARCHAR(50) NULL,
    qr_payload TEXT NULL,
    codigo_autorizacion VARCHAR(50) NULL,
    marca_tarjeta VARCHAR(30) NULL,
    ultimos4 VARCHAR(4) NULL,
    fecha_creacion DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fecha_expiracion DATETIME NULL,
    fecha_confirmacion DATETIME NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_venta_pagos_venta FOREIGN KEY (venta_id) REFERENCES ventas(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- Migracion idempotente para venta_pagos ya existentes (sin DROP INDEX).
SET @c = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'venta_pagos' AND COLUMN_NAME = 'es_simulado');
SET @sql = IF(@c = 0, 'ALTER TABLE venta_pagos ADD COLUMN es_simulado BOOLEAN NOT NULL DEFAULT FALSE', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @c = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'venta_pagos' AND COLUMN_NAME = 'estado');
SET @sql = IF(@c = 0,
    'ALTER TABLE venta_pagos ADD COLUMN estado ENUM(''PENDIENTE'', ''CONFIRMADO'', ''RECHAZADO'', ''EXPIRADO'') NOT NULL DEFAULT ''PENDIENTE''',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @c = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'venta_pagos' AND COLUMN_NAME = 'carrito_id');
SET @sql = IF(@c = 0, 'ALTER TABLE venta_pagos ADD COLUMN carrito_id VARCHAR(100) NULL', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'venta_pagos' AND INDEX_NAME = 'idx_venta_pagos_venta');
SET @sql = IF(@i = 0, 'CREATE INDEX idx_venta_pagos_venta ON venta_pagos(venta_id)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'venta_pagos' AND INDEX_NAME = 'idx_venta_pagos_estado');
SET @sql = IF(@i = 0, 'CREATE INDEX idx_venta_pagos_estado ON venta_pagos(estado)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'venta_pagos' AND INDEX_NAME = 'idx_venta_pagos_carrito');
SET @sql = IF(@i = 0, 'CREATE INDEX idx_venta_pagos_carrito ON venta_pagos(carrito_id)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'venta_pagos' AND INDEX_NAME = 'idx_venta_pagos_simulado');
SET @sql = IF(@i = 0, 'CREATE INDEX idx_venta_pagos_simulado ON venta_pagos(es_simulado)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Parametros de la pasarela simulada (valores iniciales)
INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'pagos_modo_simulacion', 'false', 'Activa la pasarela de pagos simulada (solo desarrollo/demostracion)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'pagos_modo_simulacion');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'pagos_simulacion_expira_segundos', '120', 'Segundos de vigencia de un cobro simulado antes de expirar'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'pagos_simulacion_expira_segundos');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'pagos_simulacion_confirmacion_automatica', 'false', 'Confirma automaticamente los cobros simulados al iniciarlos'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'pagos_simulacion_confirmacion_automatica');


-- ============================================================
-- RF32: GESTION DE DEVOLUCIONES Y ANULACION DE VENTAS (complemento)
-- Scripts idempotentes sobre las tablas ya definidas de devoluciones.
-- ============================================================

-- Desglose del reintegro por medio de pago (nueva tabla).
CREATE TABLE IF NOT EXISTS devolucion_pagos (
    id INT AUTO_INCREMENT PRIMARY KEY,
    devolucion_id INT NOT NULL,
    medio_pago ENUM('efectivo', 'tarjeta', 'transferencia', 'yape') NOT NULL,
    monto DECIMAL(10,2) NOT NULL,
    es_simulado BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_devolucion_pagos_devolucion FOREIGN KEY (devolucion_id) REFERENCES devoluciones(id) ON DELETE CASCADE,
    INDEX idx_devolucion_pagos_devolucion (devolucion_id),
    INDEX idx_devolucion_pagos_medio (medio_pago)
) ENGINE=InnoDB;

-- Nota de credito interna (nueva tabla). Sin integracion electronica real.
CREATE TABLE IF NOT EXISTS nota_credito (
    id INT AUTO_INCREMENT PRIMARY KEY,
    numero VARCHAR(20) NULL,
    venta_id INT NOT NULL,
    devolucion_id INT NOT NULL,
    monto DECIMAL(10,2) NOT NULL,
    fecha DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    estado VARCHAR(40) NOT NULL DEFAULT 'PENDIENTE_EMISION_ELECTRONICA',
    pendiente_emision_electronica BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_nota_credito_venta FOREIGN KEY (venta_id) REFERENCES ventas(id) ON DELETE RESTRICT,
    CONSTRAINT fk_nota_credito_devolucion FOREIGN KEY (devolucion_id) REFERENCES devoluciones(id) ON DELETE CASCADE,
    INDEX idx_nota_credito_venta (venta_id),
    INDEX idx_nota_credito_devolucion (devolucion_id),
    INDEX idx_nota_credito_fecha (fecha)
) ENGINE=InnoDB;

-- Indices requeridos sobre devoluciones (se crean solo si no existen).
SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'devoluciones' AND INDEX_NAME = 'idx_devoluciones_venta_id');
SET @sql = IF(@i = 0, 'CREATE INDEX idx_devoluciones_venta_id ON devoluciones(venta_id)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'devoluciones' AND INDEX_NAME = 'idx_devoluciones_fecha');
SET @sql = IF(@i = 0, 'CREATE INDEX idx_devoluciones_fecha ON devoluciones(fecha)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'devoluciones' AND INDEX_NAME = 'idx_devoluciones_estado');
SET @sql = IF(@i = 0, 'CREATE INDEX idx_devoluciones_estado ON devoluciones(estado)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Plazo maximo de devolucion (RF32). Valor inicial: 7 dias.
INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'dias_limite_devolucion', '7', 'Plazo maximo en dias para aceptar devoluciones (RF32)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'dias_limite_devolucion');

-- ============================================================
-- RF06: CENTRO UNIFICADO DE ALERTAS DEL SISTEMA (ABSORBE RF30)
-- Una sola tabla de alertas. La clave activa es unica mientras la
-- alerta esta en estado 'nueva' o 'leida'; al resolverse se libera.
-- ============================================================

CREATE TABLE IF NOT EXISTS alertas (
  id INT AUTO_INCREMENT PRIMARY KEY,
  tipo VARCHAR(40) NOT NULL,
  severidad VARCHAR(20) NOT NULL,
  estado VARCHAR(20) NOT NULL DEFAULT 'nueva',
  titulo VARCHAR(200) NOT NULL,
  mensaje VARCHAR(500) NULL,
  referencia INT NULL,
  umbral INT NULL,
  clave_activa VARCHAR(160) NULL,
  fecha_creacion DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  fecha_lectura DATETIME NULL,
  fecha_resolucion DATETIME NULL,
  resuelto_por VARCHAR(100) NULL,
  CONSTRAINT uk_alertas_clave_activa UNIQUE (clave_activa),
  INDEX idx_alertas_tipo_referencia_estado (tipo, referencia, estado),
  INDEX idx_alertas_estado_fecha (estado, fecha_creacion)
) ENGINE=InnoDB;

-- Indices idempotentes para instalaciones donde la tabla ya exista.
SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'alertas'
            AND INDEX_NAME = 'uk_alertas_clave_activa');
SET @sql = IF(@i = 0,
    'CREATE UNIQUE INDEX uk_alertas_clave_activa ON alertas(clave_activa)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'alertas'
            AND INDEX_NAME = 'idx_alertas_tipo_referencia_estado');
SET @sql = IF(@i = 0,
    'CREATE INDEX idx_alertas_tipo_referencia_estado ON alertas(tipo, referencia, estado)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'alertas'
            AND INDEX_NAME = 'idx_alertas_estado_fecha');
SET @sql = IF(@i = 0,
    'CREATE INDEX idx_alertas_estado_fecha ON alertas(estado, fecha_creacion)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Umbrales de vencimiento (RF06). Iniciales: 90, 60 y 30 dias.
INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'alerta_vencimiento_dias_baja', '90', 'Dias de anticipacion para alerta de vencimiento con severidad BAJA (RF06)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'alerta_vencimiento_dias_baja');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'alerta_vencimiento_dias_media', '60', 'Dias de anticipacion para alerta de vencimiento con severidad MEDIA (RF06)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'alerta_vencimiento_dias_media');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'alerta_vencimiento_dias_alta', '30', 'Dias de anticipacion para alerta de vencimiento con severidad ALTA (RF06)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'alerta_vencimiento_dias_alta');

-- Horas minimas para no repetir una alerta resuelta con la misma clave (RF06).
INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'alerta_duplicado_horas', '24', 'Horas minimas antes de repetir una alerta con el mismo tipo, referencia y umbral (RF06)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'alerta_duplicado_horas');

-- Horas maximas que una caja puede permanecer abierta antes de alertar (RF06).
INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'alerta_caja_horas_abierta', '24', 'Horas maximas que una caja puede permanecer abierta antes de generar alerta (RF06)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'alerta_caja_horas_abierta');
