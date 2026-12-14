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

-- ============================================================
-- RF40: ENVIO AUTOMATICO DE NOTIFICACIONES POR CORREO
-- Cola persistente, historial de intentos y adjuntos separados.
-- Script idempotente: no elimina indices ni usa credenciales reales.
-- ============================================================

-- El valor puede contener credenciales cifradas en AES-GCM (prefijo enc:).
ALTER TABLE parametros_sistema MODIFY COLUMN valor VARCHAR(512) NOT NULL;

CREATE TABLE IF NOT EXISTS cola_correos (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  tipo VARCHAR(30) NOT NULL,
  destinatario VARCHAR(255) NOT NULL,
  asunto VARCHAR(255) NOT NULL,
  cuerpo_html LONGTEXT NULL,
  cuerpo_texto LONGTEXT NULL,
  estado VARCHAR(30) NOT NULL DEFAULT 'PENDIENTE',
  intentos INT NOT NULL DEFAULT 0,
  proximo_intento DATETIME NULL,
  ultimo_error TEXT NULL,
  clave_idempotencia VARCHAR(191) NOT NULL,
  referencia VARCHAR(100) NULL,
  adjunto_nombre VARCHAR(255) NULL,
  usuario_id INT NULL,
  usuario_nombre VARCHAR(100) NULL,
  fecha_creacion DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  fecha_envio DATETIME NULL,
  fecha_ultimo_intento DATETIME NULL,
  CONSTRAINT uk_cola_correos_clave_idempotencia UNIQUE (clave_idempotencia),
  INDEX idx_cola_correos_estado_proximo (estado, proximo_intento),
  INDEX idx_cola_correos_fecha_creacion (fecha_creacion)
) ENGINE=InnoDB;

SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'cola_correos'
            AND INDEX_NAME = 'uk_cola_correos_clave_idempotencia');
SET @sql = IF(@i = 0,
    'CREATE UNIQUE INDEX uk_cola_correos_clave_idempotencia ON cola_correos(clave_idempotencia)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'cola_correos'
            AND INDEX_NAME = 'idx_cola_correos_estado_proximo');
SET @sql = IF(@i = 0,
    'CREATE INDEX idx_cola_correos_estado_proximo ON cola_correos(estado, proximo_intento)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'cola_correos'
            AND INDEX_NAME = 'idx_cola_correos_fecha_creacion');
SET @sql = IF(@i = 0,
    'CREATE INDEX idx_cola_correos_fecha_creacion ON cola_correos(fecha_creacion)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

CREATE TABLE IF NOT EXISTS correo_adjuntos (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  correo_id BIGINT NOT NULL,
  nombre_archivo VARCHAR(255) NOT NULL,
  tipo_contenido VARCHAR(100) NULL,
  contenido LONGBLOB NOT NULL,
  CONSTRAINT uk_correo_adjuntos_correo UNIQUE (correo_id),
  CONSTRAINT fk_correo_adjuntos_correo FOREIGN KEY (correo_id)
    REFERENCES cola_correos(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS correo_intentos (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  correo_id BIGINT NOT NULL,
  fecha_intento DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  resultado VARCHAR(30) NOT NULL,
  causa TEXT NULL,
  INDEX idx_correo_intentos_correo_fecha (correo_id, fecha_intento),
  CONSTRAINT fk_correo_intentos_correo FOREIGN KEY (correo_id)
    REFERENCES cola_correos(id) ON DELETE CASCADE
) ENGINE=InnoDB;

SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'correo_intentos'
            AND INDEX_NAME = 'idx_correo_intentos_correo_fecha');
SET @sql = IF(@i = 0,
    'CREATE INDEX idx_correo_intentos_correo_fecha ON correo_intentos(correo_id, fecha_intento)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Configuracion inicial de RF40. Las credenciales quedan SIEMPRE vacias.
INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'correo_activo', 'false', 'Activa el envio automatico de correos (RF40)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'correo_activo');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'smtp_host', '', 'Servidor SMTP para el envio de correos (RF40)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'smtp_host');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'smtp_puerto', '587', 'Puerto SMTP (RF40)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'smtp_puerto');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'smtp_usuario', '', 'Usuario SMTP; dejar vacio para usar la configuracion actual (RF40)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'smtp_usuario');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'smtp_password', '', 'Contrasena SMTP cifrada en reposo; nunca se expone por API (RF40)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'smtp_password');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'smtp_seguridad', 'STARTTLS', 'Seguridad SMTP: STARTTLS o SSL (RF40)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'smtp_seguridad');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'correo_remitente', '', 'Correo remitente de las notificaciones (RF40)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'correo_remitente');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'correo_nombre_remitente', 'ServiFarma', 'Nombre visible del remitente (RF40)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'correo_nombre_remitente');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'correo_reintentos', '3', 'Reintentos por correo despues del intento inicial (RF40)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'correo_reintentos');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'correo_intervalo_reintento_min', '3', 'Minutos entre reintentos de correo (RF40)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'correo_intervalo_reintento_min');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'correo_timeout_segundos', '10', 'Timeout de conexion, lectura y escritura SMTP en segundos (RF40)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'correo_timeout_segundos');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'correo_retencion_dias', '90', 'Dias de retencion de correos enviados antes de purgarlos (RF40)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'correo_retencion_dias');

-- Correo de notificaciones para administradores (RF40 parte 2).
SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'usuarios' AND COLUMN_NAME = 'correo');
SET @sql = IF(@i = 0,
    'ALTER TABLE usuarios ADD COLUMN correo VARCHAR(150) NULL AFTER usuario',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Hora local (America/Lima) a partir de la cual se envia el resumen diario (RF40).
INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'correo_hora_resumen', '07:00', 'Hora local (America/Lima) para enviar el resumen diario de alertas (RF40)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'correo_hora_resumen');

-- ============================================================
-- RF33 - Emision de comprobantes electronicos (parte 1)
-- Scripts idempotentes. El proveedor es SIMULADO: no se guardan
-- credenciales reales ni se realizan llamadas a SUNAT/OSE/PSE.
-- ============================================================

-- Permite almacenar credenciales cifradas (certificado/claves) sin truncar.
SET @t = (SELECT DATA_TYPE FROM INFORMATION_SCHEMA.COLUMNS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'parametros_sistema'
            AND COLUMN_NAME = 'valor');
SET @sql = IF(@t IS NOT NULL AND @t NOT IN ('text', 'mediumtext', 'longtext'),
    'ALTER TABLE parametros_sistema MODIFY valor TEXT NOT NULL',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Afectacion del IGV por producto. Por defecto GRAVADO para no alterar el
-- comportamiento actual; el contador debe revisar la clasificacion.
SET @c = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'productos'
            AND COLUMN_NAME = 'afectacion_igv');
SET @sql = IF(@c = 0,
    'ALTER TABLE productos ADD COLUMN afectacion_igv VARCHAR(20) NOT NULL DEFAULT ''GRAVADO'' AFTER stock_minimo',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

CREATE TABLE IF NOT EXISTS series_comprobante (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tipo VARCHAR(20) NOT NULL,
    serie VARCHAR(10) NOT NULL,
    ultimo_correlativo BIGINT NOT NULL DEFAULT 0,
    activa BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_series_comprobante_tipo_serie UNIQUE (tipo, serie),
    INDEX idx_series_comprobante_tipo_activa (tipo, activa)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS comprobantes_electronicos (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    venta_id INT NOT NULL,
    tipo VARCHAR(20) NOT NULL,
    serie VARCHAR(10) NOT NULL,
    correlativo BIGINT NOT NULL,
    numero_completo VARCHAR(30) NOT NULL,
    fecha_emision DATETIME NOT NULL,
    moneda VARCHAR(3) NOT NULL DEFAULT 'PEN',
    emisor_ruc VARCHAR(11) NULL,
    emisor_razon_social VARCHAR(200) NULL,
    emisor_direccion VARCHAR(250) NULL,
    emisor_ubigeo VARCHAR(10) NULL,
    cliente_tipo_documento VARCHAR(20) NULL,
    cliente_numero_documento VARCHAR(20) NULL,
    cliente_nombre VARCHAR(200) NULL,
    cliente_direccion VARCHAR(250) NULL,
    op_gravada DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    op_exonerada DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    op_inafecta DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    igv DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    total DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    vuelto DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    forma_pago VARCHAR(100) NULL,
    desglose_pagos TEXT NULL,
    estado VARCHAR(20) NOT NULL DEFAULT 'PENDIENTE',
    estado_envio VARCHAR(20) NOT NULL DEFAULT 'EN_COLA',
    intentos INT NOT NULL DEFAULT 0,
    proximo_intento DATETIME NULL,
    codigo_respuesta VARCHAR(30) NULL,
    mensaje_respuesta TEXT NULL,
    hash_xml VARCHAR(64) NULL,
    ruta_xml VARCHAR(255) NULL,
    ruta_pdf VARCHAR(255) NULL,
    ruta_cdr VARCHAR(255) NULL,
    proveedor VARCHAR(30) NULL,
    usuario_emisor VARCHAR(100) NULL,
    comprobante_referencia_id BIGINT NULL,
    motivo_nota VARCHAR(255) NULL,
    nota_credito_id INT NULL,
    rechazo_datos_cliente BOOLEAN NOT NULL DEFAULT FALSE,
    es_electronico BOOLEAN NOT NULL DEFAULT TRUE,
    fecha_creacion DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fecha_envio DATETIME NULL,
    fecha_aceptacion DATETIME NULL,
    CONSTRAINT uk_comprobantes_serie_correlativo UNIQUE (serie, correlativo),
    CONSTRAINT uk_comprobantes_numero_completo UNIQUE (numero_completo),
    CONSTRAINT fk_comprobantes_venta FOREIGN KEY (venta_id) REFERENCES ventas(id) ON DELETE RESTRICT,
    CONSTRAINT fk_comprobantes_referencia FOREIGN KEY (comprobante_referencia_id)
        REFERENCES comprobantes_electronicos(id) ON DELETE SET NULL,
    CONSTRAINT fk_comprobantes_nota_credito FOREIGN KEY (nota_credito_id)
        REFERENCES nota_credito(id) ON DELETE SET NULL,
    INDEX idx_comprobantes_estado_proximo (estado, proximo_intento),
    INDEX idx_comprobantes_venta (venta_id),
    INDEX idx_comprobantes_referencia (comprobante_referencia_id),
    INDEX idx_comprobantes_nota_credito (nota_credito_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS comprobante_intentos (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    comprobante_id BIGINT NOT NULL,
    numero_intento INT NOT NULL,
    fecha_intento DATETIME NOT NULL,
    resultado VARCHAR(20) NULL,
    codigo_respuesta VARCHAR(30) NULL,
    mensaje TEXT NULL,
    tipo_error VARCHAR(30) NOT NULL DEFAULT 'NINGUNO',
    duracion_ms BIGINT NULL,
    CONSTRAINT fk_comprobante_intentos_comprobante FOREIGN KEY (comprobante_id)
        REFERENCES comprobantes_electronicos(id) ON DELETE CASCADE,
    INDEX idx_comprobante_intentos_comprobante_fecha (comprobante_id, fecha_intento)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS comprobante_detalles (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    comprobante_id BIGINT NOT NULL,
    item INT NOT NULL,
    codigo VARCHAR(50) NULL,
    descripcion VARCHAR(200) NULL,
    unidad VARCHAR(10) NOT NULL DEFAULT 'NIU',
    cantidad DECIMAL(12,2) NOT NULL,
    valor_unitario DECIMAL(12,6) NOT NULL,
    precio_unitario DECIMAL(12,6) NOT NULL,
    afectacion_igv VARCHAR(20) NOT NULL,
    igv_linea DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    total_linea DECIMAL(12,2) NOT NULL,
    CONSTRAINT fk_comprobante_detalles_comprobante FOREIGN KEY (comprobante_id)
        REFERENCES comprobantes_electronicos(id) ON DELETE CASCADE,
    INDEX idx_comprobante_detalles_comprobante (comprobante_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS comprobante_archivos (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    comprobante_id BIGINT NOT NULL,
    xml_contenido MEDIUMTEXT NULL,
    pdf_contenido LONGBLOB NULL,
    cdr_contenido LONGBLOB NULL,
    xml_firmado BOOLEAN NOT NULL DEFAULT FALSE,
    advertencia_firma VARCHAR(255) NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_comprobante_archivos_comprobante UNIQUE (comprobante_id),
    CONSTRAINT fk_comprobante_archivos_comprobante FOREIGN KEY (comprobante_id)
        REFERENCES comprobantes_electronicos(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- Indices idempotentes por si las tablas ya existian sin ellos.
SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'series_comprobante'
            AND INDEX_NAME = 'uk_series_comprobante_tipo_serie');
SET @sql = IF(@i = 0,
    'CREATE UNIQUE INDEX uk_series_comprobante_tipo_serie ON series_comprobante(tipo, serie)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'comprobantes_electronicos'
            AND INDEX_NAME = 'idx_comprobantes_estado_proximo');
SET @sql = IF(@i = 0,
    'CREATE INDEX idx_comprobantes_estado_proximo ON comprobantes_electronicos(estado, proximo_intento)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'comprobantes_electronicos'
            AND INDEX_NAME = 'idx_comprobantes_venta');
SET @sql = IF(@i = 0,
    'CREATE INDEX idx_comprobantes_venta ON comprobantes_electronicos(venta_id)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'comprobante_detalles'
            AND INDEX_NAME = 'idx_comprobante_detalles_comprobante');
SET @sql = IF(@i = 0,
    'CREATE INDEX idx_comprobante_detalles_comprobante ON comprobante_detalles(comprobante_id)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Configuracion inicial de RF33. Las credenciales quedan SIEMPRE vacias.
INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'comprobante_proveedor', 'SIMULADO', 'Proveedor de comprobantes electronicos (RF33)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'comprobante_proveedor');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'comprobante_serie_boleta', 'B001', 'Serie de boletas electronicas (RF33)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'comprobante_serie_boleta');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'comprobante_serie_factura', 'F001', 'Serie de facturas electronicas (RF33)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'comprobante_serie_factura');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'comprobante_umbral_identificacion', '700.00', 'Monto desde el cual la boleta exige documento del cliente (RF33)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'comprobante_umbral_identificacion');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'igv_porcentaje', '18', 'Porcentaje de IGV aplicado a los comprobantes (RF33)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'igv_porcentaje');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'comprobante_emisor_ruc', '10474101156', 'RUC del emisor de los comprobantes (RF33)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'comprobante_emisor_ruc');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'comprobante_emisor_razon_social', 'ServiFarma', 'Razon social del emisor (RF33)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'comprobante_emisor_razon_social');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'comprobante_emisor_direccion', 'Av. sinchi roca, Abancay - Apurimac', 'Direccion fiscal del emisor (RF33)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'comprobante_emisor_direccion');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'comprobante_ubigeo', '', 'Ubigeo del emisor (RF33; opcional)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'comprobante_ubigeo');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'comprobante_simulacion_resultado', 'ACEPTAR', 'Resultado del proveedor simulado: ACEPTAR, RECHAZAR, RECHAZAR_CLIENTE, SIN_CONEXION, ERROR_AUTENTICACION o ERROR_CONFIGURACION (RF33)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'comprobante_simulacion_resultado');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'comprobante_certificado', '', 'Certificado digital cifrado; nunca se expone por API (RF33)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'comprobante_certificado');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'comprobante_certificado_clave', '', 'Clave del certificado cifrada; nunca se expone por API (RF33)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'comprobante_certificado_clave');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'comprobante_sol_usuario', '', 'Usuario SOL cifrado; nunca se expone por API (RF33)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'comprobante_sol_usuario');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'comprobante_sol_clave', '', 'Clave SOL cifrada; nunca se expone por API (RF33)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'comprobante_sol_clave');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'comprobante_ose_usuario', '', 'Usuario OSE/PSE cifrado; nunca se expone por API (RF33)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'comprobante_ose_usuario');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'comprobante_ose_clave', '', 'Clave OSE/PSE cifrada; nunca se expone por API (RF33)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'comprobante_ose_clave');

-- Series iniciales para emitir el primer comprobante.
INSERT INTO series_comprobante (tipo, serie, ultimo_correlativo, activa)
SELECT 'BOLETA', 'B001', 0, TRUE
WHERE NOT EXISTS (SELECT 1 FROM series_comprobante WHERE tipo = 'BOLETA' AND serie = 'B001');

INSERT INTO series_comprobante (tipo, serie, ultimo_correlativo, activa)
SELECT 'FACTURA', 'F001', 0, TRUE
WHERE NOT EXISTS (SELECT 1 FROM series_comprobante WHERE tipo = 'FACTURA' AND serie = 'F001');

-- ============================================================
-- RF33 parte 2: cola offline, reenvío, alertas y notas de crédito
-- Script idempotente para bases creadas con la parte 1.
-- ============================================================

SET @c = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'comprobantes_electronicos'
            AND COLUMN_NAME = 'comprobante_referencia_id');
SET @sql = IF(@c = 0,
    'ALTER TABLE comprobantes_electronicos ADD COLUMN comprobante_referencia_id BIGINT NULL',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @c = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'comprobantes_electronicos'
            AND COLUMN_NAME = 'motivo_nota');
SET @sql = IF(@c = 0,
    'ALTER TABLE comprobantes_electronicos ADD COLUMN motivo_nota VARCHAR(255) NULL',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @c = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'comprobantes_electronicos'
            AND COLUMN_NAME = 'nota_credito_id');
SET @sql = IF(@c = 0,
    'ALTER TABLE comprobantes_electronicos ADD COLUMN nota_credito_id INT NULL',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @c = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'comprobantes_electronicos'
            AND COLUMN_NAME = 'rechazo_datos_cliente');
SET @sql = IF(@c = 0,
    'ALTER TABLE comprobantes_electronicos ADD COLUMN rechazo_datos_cliente BOOLEAN NOT NULL DEFAULT FALSE',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'comprobantes_electronicos'
            AND INDEX_NAME = 'idx_comprobantes_referencia');
SET @sql = IF(@i = 0,
    'CREATE INDEX idx_comprobantes_referencia ON comprobantes_electronicos(comprobante_referencia_id)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'comprobantes_electronicos'
            AND INDEX_NAME = 'idx_comprobantes_nota_credito');
SET @sql = IF(@i = 0,
    'CREATE INDEX idx_comprobantes_nota_credito ON comprobantes_electronicos(nota_credito_id)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @f = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'comprobantes_electronicos'
            AND CONSTRAINT_NAME = 'fk_comprobantes_referencia');
SET @sql = IF(@f = 0,
    'ALTER TABLE comprobantes_electronicos ADD CONSTRAINT fk_comprobantes_referencia FOREIGN KEY (comprobante_referencia_id) REFERENCES comprobantes_electronicos(id) ON DELETE SET NULL',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @f = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'comprobantes_electronicos'
            AND CONSTRAINT_NAME = 'fk_comprobantes_nota_credito');
SET @sql = IF(@f = 0,
    'ALTER TABLE comprobantes_electronicos ADD CONSTRAINT fk_comprobantes_nota_credito FOREIGN KEY (nota_credito_id) REFERENCES nota_credito(id) ON DELETE SET NULL',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'comprobante_serie_nota_credito_boleta', 'BC01', 'Serie de notas de credito de boletas (RF33)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'comprobante_serie_nota_credito_boleta');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'comprobante_serie_nota_credito_factura', 'FC01', 'Serie de notas de credito de facturas (RF33)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'comprobante_serie_nota_credito_factura');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'comprobante_reintento_minutos', '5', 'Minutos entre reintentos por falla de conexion (RF33)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'comprobante_reintento_minutos');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'comprobante_reintento_configuracion_minutos', '30', 'Minutos entre reintentos por autenticacion/configuracion (RF33)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'comprobante_reintento_configuracion_minutos');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'comprobante_timeout_conexion_segundos', '5', 'Timeout de conexion con el proveedor (RF33)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'comprobante_timeout_conexion_segundos');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'comprobante_timeout_lectura_segundos', '10', 'Timeout de lectura con el proveedor (RF33)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'comprobante_timeout_lectura_segundos');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'comprobante_lote_reenvio', '20', 'Cantidad maxima de comprobantes por lote de reenvio (RF33)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'comprobante_lote_reenvio');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'comprobante_estancado_minutos', '10', 'Minutos para recuperar comprobantes atascados en ENVIANDO (RF33)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'comprobante_estancado_minutos');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'comprobante_alerta_pendiente_horas', '24', 'Horas para alertar comprobantes pendientes (RF33)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'comprobante_alerta_pendiente_horas');

INSERT INTO series_comprobante (tipo, serie, ultimo_correlativo, activa)
SELECT 'NOTA_CREDITO', 'BC01', 0, TRUE
WHERE NOT EXISTS (SELECT 1 FROM series_comprobante WHERE tipo = 'NOTA_CREDITO' AND serie = 'BC01');

INSERT INTO series_comprobante (tipo, serie, ultimo_correlativo, activa)
SELECT 'NOTA_CREDITO', 'FC01', 0, TRUE
WHERE NOT EXISTS (SELECT 1 FROM series_comprobante WHERE tipo = 'NOTA_CREDITO' AND serie = 'FC01');

-- ============================================================
-- RF36: control de stock por ubicación física
-- Script idempotente para bases creadas previamente.
-- ============================================================

-- Bandera de cadena de frío en productos.
SET @c = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'productos'
            AND COLUMN_NAME = 'requiere_cadena_frio');
SET @sql = IF(@c = 0,
    'ALTER TABLE productos ADD COLUMN requiere_cadena_frio BOOLEAN NOT NULL DEFAULT FALSE',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

CREATE TABLE IF NOT EXISTS ubicaciones (
    id INT AUTO_INCREMENT PRIMARY KEY,
    codigo VARCHAR(20) NOT NULL,
    nombre VARCHAR(100) NOT NULL,
    tipo ENUM('ALMACEN','VITRINA','ESTANTE','REFRIGERADO') NOT NULL,
    descripcion VARCHAR(255) NULL,
    activa BOOLEAN NOT NULL DEFAULT TRUE,
    es_defecto BOOLEAN NOT NULL DEFAULT FALSE,
    fecha_creacion TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_ubicaciones_codigo UNIQUE (codigo)
);

CREATE TABLE IF NOT EXISTS lote_ubicaciones (
    id INT AUTO_INCREMENT PRIMARY KEY,
    lote_id INT NOT NULL,
    ubicacion_id INT NOT NULL,
    cantidad INT NOT NULL DEFAULT 0,
    CONSTRAINT uk_lote_ubicaciones_lote_ubicacion UNIQUE (lote_id, ubicacion_id),
    CONSTRAINT fk_lote_ubicaciones_lote FOREIGN KEY (lote_id) REFERENCES lotes(id) ON DELETE CASCADE,
    CONSTRAINT fk_lote_ubicaciones_ubicacion FOREIGN KEY (ubicacion_id) REFERENCES ubicaciones(id) ON DELETE RESTRICT,
    INDEX idx_lote_ubicaciones_lote (lote_id),
    INDEX idx_lote_ubicaciones_ubicacion (ubicacion_id)
);

CREATE TABLE IF NOT EXISTS traslados_ubicacion (
    id INT AUTO_INCREMENT PRIMARY KEY,
    lote_id INT NOT NULL,
    origen_id INT NOT NULL,
    destino_id INT NOT NULL,
    cantidad INT NOT NULL,
    usuario_id INT NULL,
    fecha DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    motivo VARCHAR(255) NULL,
    CONSTRAINT fk_traslados_ubicacion_lote FOREIGN KEY (lote_id) REFERENCES lotes(id) ON DELETE CASCADE,
    CONSTRAINT fk_traslados_ubicacion_origen FOREIGN KEY (origen_id) REFERENCES ubicaciones(id) ON DELETE RESTRICT,
    CONSTRAINT fk_traslados_ubicacion_destino FOREIGN KEY (destino_id) REFERENCES ubicaciones(id) ON DELETE RESTRICT,
    CONSTRAINT fk_traslados_ubicacion_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios(id) ON DELETE SET NULL,
    INDEX idx_traslados_ubicacion_lote (lote_id),
    INDEX idx_traslados_ubicacion_fecha (fecha)
);

CREATE TABLE IF NOT EXISTS detalle_venta_ubicaciones (
    id INT AUTO_INCREMENT PRIMARY KEY,
    detalle_venta_id INT NOT NULL,
    lote_id INT NOT NULL,
    ubicacion_id INT NOT NULL,
    cantidad INT NOT NULL,
    CONSTRAINT fk_detalle_venta_ubicaciones_detalle FOREIGN KEY (detalle_venta_id) REFERENCES detalle_ventas(id) ON DELETE CASCADE,
    CONSTRAINT fk_detalle_venta_ubicaciones_lote FOREIGN KEY (lote_id) REFERENCES lotes(id) ON DELETE RESTRICT,
    CONSTRAINT fk_detalle_venta_ubicaciones_ubicacion FOREIGN KEY (ubicacion_id) REFERENCES ubicaciones(id) ON DELETE RESTRICT,
    INDEX idx_detalle_venta_ubicaciones_detalle (detalle_venta_id),
    INDEX idx_detalle_venta_ubicaciones_lote (lote_id)
);

-- Índices idempotentes si la tabla ya existía sin ellos.
SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'detalle_venta_ubicaciones'
            AND INDEX_NAME = 'idx_detalle_venta_ubicaciones_detalle');
SET @sql = IF(@i = 0,
    'CREATE INDEX idx_detalle_venta_ubicaciones_detalle ON detalle_venta_ubicaciones(detalle_venta_id)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'detalle_venta_ubicaciones'
            AND INDEX_NAME = 'idx_detalle_venta_ubicaciones_lote');
SET @sql = IF(@i = 0,
    'CREATE INDEX idx_detalle_venta_ubicaciones_lote ON detalle_venta_ubicaciones(lote_id)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Ubicaciones base (una por tipo, con ALMACEN como defecto general).
INSERT INTO ubicaciones (codigo, nombre, tipo, descripcion, activa, es_defecto)
SELECT 'ALM-01', 'Almacén principal', 'ALMACEN', 'Almacén general de mercadería', TRUE, TRUE
WHERE NOT EXISTS (SELECT 1 FROM ubicaciones WHERE codigo = 'ALM-01');

INSERT INTO ubicaciones (codigo, nombre, tipo, descripcion, activa, es_defecto)
SELECT 'VIT-01', 'Vitrina principal', 'VITRINA', 'Vitrina de atención al público', TRUE, TRUE
WHERE NOT EXISTS (SELECT 1 FROM ubicaciones WHERE codigo = 'VIT-01');

INSERT INTO ubicaciones (codigo, nombre, tipo, descripcion, activa, es_defecto)
SELECT 'EST-01', 'Estante principal', 'ESTANTE', 'Estante de reposición rápida', TRUE, TRUE
WHERE NOT EXISTS (SELECT 1 FROM ubicaciones WHERE codigo = 'EST-01');

INSERT INTO ubicaciones (codigo, nombre, tipo, descripcion, activa, es_defecto)
SELECT 'REF-01', 'Refrigerado', 'REFRIGERADO', 'Cámara/refrigeradora para cadena de frío', TRUE, TRUE
WHERE NOT EXISTS (SELECT 1 FROM ubicaciones WHERE codigo = 'REF-01');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'ubicacion_prioridad_ingreso', 'ALMACEN,VITRINA,ESTANTE,REFRIGERADO',
       'Orden de tipos de ubicación para ingresos de stock (RF36)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'ubicacion_prioridad_ingreso');

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'ubicacion_prioridad_picking', 'VITRINA,ESTANTE,ALMACEN,REFRIGERADO',
       'Orden de tipos de ubicación para picking FEFO (RF36)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'ubicacion_prioridad_picking');

-- Backfill: lotes con stock previo sin ubicaciones asignadas.
INSERT INTO lote_ubicaciones (lote_id, ubicacion_id, cantidad)
SELECT l.id,
       (SELECT u.id FROM ubicaciones u
         WHERE u.activa = TRUE
           AND u.tipo = CASE WHEN p.requiere_cadena_frio THEN 'REFRIGERADO' ELSE 'ALMACEN' END
         ORDER BY u.es_defecto DESC, u.codigo ASC
         LIMIT 1),
       l.cantidad
FROM lotes l
JOIN productos p ON p.id = l.producto_id
WHERE l.cantidad > 0
  AND NOT EXISTS (SELECT 1 FROM lote_ubicaciones lu WHERE lu.lote_id = l.id)
  AND EXISTS (SELECT 1 FROM ubicaciones u2
               WHERE u2.activa = TRUE
                 AND u2.tipo = CASE WHEN p.requiere_cadena_frio THEN 'REFRIGERADO' ELSE 'ALMACEN' END);

-- ============================================================
-- RF37: transferencia de stock entre ubicaciones
-- Script idempotente para bases creadas previamente.
-- ============================================================

CREATE TABLE IF NOT EXISTS transferencias_stock (
    id INT AUTO_INCREMENT PRIMARY KEY,
    codigo VARCHAR(12) NULL,
    lote_id INT NOT NULL,
    ubicacion_origen_id INT NOT NULL,
    ubicacion_destino_id INT NOT NULL,
    cantidad INT NOT NULL,
    estado ENUM('SOLICITADA','COMPLETADA','ANULADA') NOT NULL DEFAULT 'SOLICITADA',
    motivo VARCHAR(255) NOT NULL,
    motivo_anulacion VARCHAR(255) NULL,
    usuario_solicita_id INT NOT NULL,
    fecha_solicitud DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    usuario_resuelve_id INT NULL,
    fecha_resolucion DATETIME NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_transferencias_stock_codigo UNIQUE (codigo),
    CONSTRAINT fk_transferencias_stock_lote FOREIGN KEY (lote_id) REFERENCES lotes(id) ON DELETE RESTRICT,
    CONSTRAINT fk_transferencias_stock_origen FOREIGN KEY (ubicacion_origen_id) REFERENCES ubicaciones(id) ON DELETE RESTRICT,
    CONSTRAINT fk_transferencias_stock_destino FOREIGN KEY (ubicacion_destino_id) REFERENCES ubicaciones(id) ON DELETE RESTRICT,
    CONSTRAINT fk_transferencias_stock_usuario_solicita FOREIGN KEY (usuario_solicita_id) REFERENCES usuarios(id) ON DELETE RESTRICT,
    CONSTRAINT fk_transferencias_stock_usuario_resuelve FOREIGN KEY (usuario_resuelve_id) REFERENCES usuarios(id) ON DELETE SET NULL,
    CONSTRAINT chk_transferencias_stock_cantidad_positiva CHECK (cantidad > 0),
    INDEX idx_transferencias_stock_estado_fecha (estado, fecha_solicitud),
    INDEX idx_transferencias_stock_lote (lote_id),
    INDEX idx_transferencias_stock_usuario_solicita (usuario_solicita_id)
);

-- Enlace del traslado ejecutado (RF36) con su transferencia (RF37).
SET @c = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'traslados_ubicacion'
            AND COLUMN_NAME = 'transferencia_id');
SET @sql = IF(@c = 0,
    'ALTER TABLE traslados_ubicacion ADD COLUMN transferencia_id INT NULL',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @f = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'traslados_ubicacion'
            AND CONSTRAINT_NAME = 'fk_traslados_ubicacion_transferencia');
SET @sql = IF(@f = 0,
    'ALTER TABLE traslados_ubicacion ADD CONSTRAINT fk_traslados_ubicacion_transferencia FOREIGN KEY (transferencia_id) REFERENCES transferencias_stock(id) ON DELETE SET NULL',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'traslados_ubicacion'
            AND INDEX_NAME = 'idx_traslados_ubicacion_transferencia');
SET @sql = IF(@i = 0,
    'CREATE INDEX idx_traslados_ubicacion_transferencia ON traslados_ubicacion(transferencia_id)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

INSERT INTO parametros_sistema (clave, valor, descripcion)
SELECT 'transferencia_alerta_horas', '4',
       'Horas para escalar a severidad ALTA una transferencia de stock pendiente (RF37)'
WHERE NOT EXISTS (SELECT 1 FROM parametros_sistema WHERE clave = 'transferencia_alerta_horas');

-- ============================================================
-- RF38: panel de indicadores gerenciales
-- Indices idempotentes para las consultas agregadas del panel.
-- No se eliminan indices existentes (algunos los usan las
-- claves foraneas); ventas(fecha, estado, total) y los indices
-- simples de venta_id/lote_id ya existen mas arriba.
-- ============================================================

SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'detalle_ventas'
            AND INDEX_NAME = 'idx_rf38_detalle_venta_costo');
SET @sql = IF(@i = 0,
    'CREATE INDEX idx_rf38_detalle_venta_costo ON detalle_ventas(venta_id, lote_id, cantidad, precio_compra_unitario, precio_unitario_venta)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'detalle_ventas'
            AND INDEX_NAME = 'idx_rf38_detalle_lote_costo');
SET @sql = IF(@i = 0,
    'CREATE INDEX idx_rf38_detalle_lote_costo ON detalle_ventas(lote_id, venta_id, cantidad, precio_compra_unitario)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'venta_pagos'
            AND INDEX_NAME = 'idx_rf38_venta_pagos_resumen');
SET @sql = IF(@i = 0,
    'CREATE INDEX idx_rf38_venta_pagos_resumen ON venta_pagos(venta_id, estado, es_simulado, medio_pago, monto)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'venta_pagos'
            AND INDEX_NAME = 'idx_rf38_venta_pagos_simulados');
SET @sql = IF(@i = 0,
    'CREATE INDEX idx_rf38_venta_pagos_simulados ON venta_pagos(es_simulado, estado, fecha_creacion, medio_pago, monto)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'devoluciones'
            AND INDEX_NAME = 'idx_rf38_devoluciones_periodo');
SET @sql = IF(@i = 0,
    'CREATE INDEX idx_rf38_devoluciones_periodo ON devoluciones(fecha, estado, monto_devuelto)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'movimientos_stock'
            AND INDEX_NAME = 'idx_rf38_movimientos_merma');
SET @sql = IF(@i = 0,
    'CREATE INDEX idx_rf38_movimientos_merma ON movimientos_stock(tipo_movimiento, fecha, costo_unitario, cantidad)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @i = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
          WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'lotes'
            AND INDEX_NAME = 'idx_rf38_lotes_vencimiento_stock');
SET @sql = IF(@i = 0,
    'CREATE INDEX idx_rf38_lotes_vencimiento_stock ON lotes(fecha_vencimiento, cantidad, estado)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ============================================================
-- MÓDULO DE CONFIGURACIONES DINÁMICAS
-- Edición de ciertos valores de application.properties sin reiniciar,
-- solo para ADMIN y con doble verificación (contraseña + código por correo).
-- ============================================================
CREATE TABLE IF NOT EXISTS system_configurations (
    config_key   VARCHAR(100) NOT NULL,
    config_value TEXT NULL,
    description  VARCHAR(200) NULL,
    updated_by   VARCHAR(50) NULL,
    updated_at   DATETIME NULL,
    PRIMARY KEY (config_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
