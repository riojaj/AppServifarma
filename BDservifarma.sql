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
-- NOTA: En MySQL, los valores NULL no se consideran duplicados en un índice UNIQUE, 
-- por lo que los lotes antiguos (con factura NULL) no darán error.
ALTER TABLE lotes 
ADD CONSTRAINT uk_proveedor_factura UNIQUE (proveedor_id, numero_factura);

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
