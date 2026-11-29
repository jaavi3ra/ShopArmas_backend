alter table venta
    add column clave_compra uuid,
    add column huella_compra varchar(64),
    add column confirmacion_compra text,
    add constraint uq_venta_intento unique (id_usuario, clave_compra);
