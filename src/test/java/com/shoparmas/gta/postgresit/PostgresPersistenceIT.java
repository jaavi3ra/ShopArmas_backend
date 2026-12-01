package com.shoparmas.gta.postgresit;

import com.shoparmas.gta.DTO.ImagenProductoDTO;
import com.shoparmas.gta.DTO.ProductoDTO;
import com.shoparmas.gta.DTO.RegistroSolicitud;
import com.shoparmas.gta.GtaApplication;
import com.shoparmas.gta.repository.DetalleVentaRepository;
import com.shoparmas.gta.repository.DireccionRepository;
import com.shoparmas.gta.repository.FavoritoRepository;
import com.shoparmas.gta.repository.UsuarioRepository;
import com.shoparmas.gta.repository.VentaRepository;
import com.shoparmas.gta.security.UsuarioDetailsService;
import com.shoparmas.gta.service.ImagenProductoService;
import com.shoparmas.gta.service.ProductoService;
import com.shoparmas.gta.service.UsuarioService;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(classes = GtaApplication.class)
@ActiveProfiles("test")
@ContextConfiguration(initializers = PostgresTestConnection.class)
@Transactional
class PostgresPersistenceIT {

    @Autowired private JdbcTemplate sql;
    @Autowired private com.shoparmas.gta.service.CompraService compras;
    @Autowired private EntityManager jpa;
    @Autowired private ProductoService productos;
    @Autowired private ImagenProductoService imagenes;
    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.shoparmas.gta.service.ImgBbClient imgBb;
    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.shoparmas.gta.service.ArchivosImagenProducto archivos;
    @Autowired private UsuarioService usuarios;
    @Autowired private UsuarioDetailsService autenticacion;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private DireccionRepository direcciones;
    @Autowired private FavoritoRepository favoritos;
    @Autowired private VentaRepository ventas;
    @Autowired private DetalleVentaRepository detalles;

    @Test
    void persisteUrlDeCargaYReemplazoEnPostgres() {
        int id = productos.crearProducto(productoNuevo()).getIdProducto();
        jpa.flush();
        sql.update("update producto set activo=true where id_producto=?", id);
        jpa.clear();
        var archivo = new org.springframework.mock.web.MockMultipartFile("archivo", new byte[] {1});
        byte[] webp = {1};
        org.mockito.Mockito.when(archivos.leerWebp(archivo)).thenReturn(webp);
        String primera = "https://i.ibb.co/primera.webp";
        String reemplazo = "https://i.ibb.co/reemplazo.webp";
        org.mockito.Mockito.when(imgBb.subir(webp)).thenReturn(primera, reemplazo);

        int idImagen = imagenes.subirArchivo(id, null, true, archivo).getIdImagen();
        jpa.clear();
        assertThat(productos.obtenerProductoActivoPorId(id).orElseThrow().getImagenes()).containsExactly(primera);
        imagenes.subirArchivo(id, idImagen, true, archivo);
        jpa.clear();
        assertThat(productos.obtenerProductoActivoPorId(id).orElseThrow().getImagenes()).containsExactly(reemplazo);
        assertThat(primero("select count(*) from imagenproducto where id_producto=?", id)).isEqualTo(1);
    }

    @Test
    void flywayAplicaV1AV3YElContextoValidaHibernate() {
        assertThat(sql.queryForList("""
                select version from flyway_schema_history where success and version is not null
                order by installed_rank
                """, String.class)).containsExactly("1", "2", "3");
        assertThat(primero("select count(*) from producto")).isPositive();
        assertThat(primero("select count(*) from rol where nombre_rol = 'Usuario'")).isEqualTo(1);
    }

    @Test
    void persisteYActualizaRelacionesDeProductosEImagenes() {
        ProductoDTO dto = productoNuevo();
        int id = productos.crearProducto(dto).getIdProducto();
        jpa.flush();
        jpa.clear();
        assertThat(productos.obtenerProductoPorId(id).getIdEstadoArma()).isEqualTo(dto.getIdEstadoArma());
        assertThat(productos.obtenerProductoPorId(id).getIdSubcategoria()).isEqualTo(dto.getIdSubcategoria());

        dto.setIdEstadoArma(primero("select max(id_estado_arma) from estadoarma"));
        dto.setIdSubcategoria(primero("select max(id_subcategoria) from subcategoria"));
        productos.actualizarProducto(id, dto);
        ImagenProductoDTO imagen = new ImagenProductoDTO();
        imagen.setIdProducto(id);
        imagen.setUrlImagen("https://example.test/catalogo.png");
        imagen.setImagenPrincipal(false);
        int idImagen = imagenes.crearImagenProducto(imagen).getIdImagen();
        jpa.flush();
        jpa.clear();
        assertThat(imagenes.obtenerImagenProductoPorId(idImagen).getIdProducto()).isEqualTo(id);
        imagen.setIdProducto(null);
        imagen.setUrlImagen("https://example.test/actualizada.png");
        imagenes.actualizarImagenProducto(idImagen, imagen);
        jpa.flush();
        jpa.clear();

        assertThat(productos.obtenerProductoPorId(id).getIdEstadoArma()).isEqualTo(dto.getIdEstadoArma());
        assertThat(productos.obtenerProductoPorId(id).getIdSubcategoria()).isEqualTo(dto.getIdSubcategoria());
        assertThat(imagenes.obtenerImagenProductoPorId(idImagen).getIdProducto()).isEqualTo(id);
    }

    @Test
    void postgresqlRechazaImagenConProductoInexistente() {
        assertSqlState("23503", () -> sql.update("""
                insert into imagenproducto(id_producto, url_imagen) values (-1, 'https://example.test/invalida.png')
                """));
    }

    @Test
    void postgresqlRechazaImagenSinProducto() {
        assertSqlState("23502", () -> sql.update("""
                insert into imagenproducto(id_producto, url_imagen) values (null, 'https://example.test/invalida.png')
                """));
    }

    @Test
    void guardaUsuarioYPuedeAutenticarSuHashPbkdf2() {
        String correo = correoNuevo();
        String clave = "Prueba-Local-" + UUID.randomUUID();
        var creado = usuarios.registrarUsuario(new RegistroSolicitud("Prueba PG", correo, clave));
        jpa.flush();
        jpa.clear();

        var guardado = usuarioRepository.findByCorreo(correo).orElseThrow();
        assertThat(guardado.getIdUsuario()).isEqualTo(creado.getIdUsuario());
        assertThat(guardado.getContrasenaHash()).startsWith("{pbkdf2@SpringSecurity_v5_8}").isNotEqualTo(clave);
        assertThat(autenticacion.autenticar(correo, clave).perfil().rol()).isEqualTo("Usuario");
        assertThatThrownBy(() -> autenticacion.autenticar(correo, "clave-distinta"))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void repositoriosRestringenDireccionesFavoritosVentasYDetallesAlPropietario() {
        int a = usuarioNuevo();
        int b = usuarioNuevo();
        int producto = productos.crearProducto(productoNuevo()).getIdProducto();
        int region = primero("insert into region(nombre_region) values ('Region IT') returning id_region");
        int comuna = primero("insert into comuna(nombre_comuna,id_region) values ('Comuna IT', ?) returning id_comuna", region);
        int direccionA = direccion(a, comuna);
        int segundaDireccionA = direccion(a, comuna);
        int direccionB = direccion(b, comuna);
        sql.update("insert into favorito(id_usuario,id_producto) values (?,?),(?,?)", a, producto, b, producto);
        int ventaA = venta(a, direccionA);
        int ventaB = venta(b, direccionB);
        int detalleA = detalle(ventaA, producto);
        int detalleB = detalle(ventaB, producto);

        assertThat(direcciones.findByIdDireccionAndUsuario_IdUsuario(direccionA, a)).isPresent();
        assertThat(direcciones.findByIdDireccionAndUsuario_IdUsuario(direccionB, a)).isEmpty();
        assertThat(direcciones.findAllByUsuario_IdUsuarioOrderByIdDireccionAsc(a))
                .extracting(direccion -> direccion.getIdDireccion()).containsExactly(direccionA, segundaDireccionA);
        assertThat(direcciones.findAllByUsuario_IdUsuarioOrderByIdDireccionAsc(b))
                .extracting(direccion -> direccion.getIdDireccion()).containsExactly(direccionB);
        assertThat(favoritos.findAllById_IdUsuario(a)).singleElement().satisfies(f ->
                assertThat(f.getId().getIdUsuario()).isEqualTo(a));
        assertThat(favoritos.findAllById_IdUsuario(b)).singleElement().satisfies(f ->
                assertThat(f.getId().getIdUsuario()).isEqualTo(b));
        assertThat(ventas.findByIdVentaAndUsuario_IdUsuario(ventaA, a)).isPresent();
        assertThat(ventas.findByIdVentaAndUsuario_IdUsuario(ventaB, a)).isEmpty();
        assertThat(detalles.findByIdDetalleVentaAndVenta_Usuario_IdUsuario(detalleA, a)).isPresent();
        assertThat(detalles.findByIdDetalleVentaAndVenta_Usuario_IdUsuario(detalleB, a)).isEmpty();
    }

    @Test
    void desactivarConservaFavoritosYEliminarAplicaLaCascada() {
        int usuario = usuarioNuevo();
        var dto = productoNuevo();
        int producto = productos.crearProducto(dto).getIdProducto();
        sql.update("insert into favorito(id_usuario,id_producto) values (?,?)", usuario, producto);
        sql.update("insert into imagenproducto(id_producto,url_imagen) values (?, 'https://example.test/cascada.png')", producto);
        dto.setActivo(false);
        productos.actualizarProducto(producto, dto);
        jpa.flush();
        jpa.clear();

        assertThat(productos.obtenerProductoActivoPorId(producto)).isEmpty();
        assertThat(primero("select count(*) from favorito where id_producto=?", producto)).isEqualTo(1);
        productos.eliminarProducto(producto);
        jpa.flush();
        assertThat(primero("select count(*) from favorito where id_producto=?", producto)).isZero();
        assertThat(primero("select count(*) from imagenproducto where id_producto=?", producto)).isZero();
    }

    @Test
    void detalleDeVentaImpideElBorradoFisico() {
        int producto = productos.crearProducto(productoNuevo()).getIdProducto();
        detalle(venta(usuarioNuevo(), null), producto);
        assertSqlState("23503", () -> sql.update("delete from producto where id_producto=?", producto));
    }

    @Test
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    void revisionDetectaEdicionesObsoletasYPublicacionConcurrente() throws Exception {
        var datos = productoNuevo();
        var creado = productos.crearProducto(datos);
        int id = creado.getIdProducto();
        assertThat(creado.getRevision()).matches("[0-9]+");
        datos.setRevision(creado.getRevision());
        datos.setNombreProducto("Edición vigente");
        var editado = productos.actualizarProducto(id, datos);
        assertThat(editado.getRevision()).isNotEqualTo(creado.getRevision());
        datos.setNombreProducto("Edición obsoleta");
        assertThatThrownBy(() -> productos.actualizarProducto(id, datos))
                .isInstanceOf(org.springframework.web.server.ResponseStatusException.class)
                .hasMessageContaining("409");
        assertThat(productos.obtenerProductoPorId(id).getNombreProducto()).isEqualTo("Edición vigente");

        var escritor = productos.obtenerProductoPorId(id);
        escritor.setNombreProducto("Edición concurrente");
        escritor.setActivo(null);
        try (var hilos = java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var inicio = new java.util.concurrent.CyclicBarrier(2);
            var edicion = hilos.submit(() -> {
                inicio.await(10, java.util.concurrent.TimeUnit.SECONDS);
                return resultadoEscritura(() -> productos.actualizarProducto(id, escritor));
            });
            var publicacion = hilos.submit(() -> {
                inicio.await(10, java.util.concurrent.TimeUnit.SECONDS);
                return resultadoEscritura(() -> productos.cambiarPublicacion(id, false, editado.getRevision()));
            });
            boolean ganoEdicion = edicion.get(15, java.util.concurrent.TimeUnit.SECONDS);
            boolean ganoPublicacion = publicacion.get(15, java.util.concurrent.TimeUnit.SECONDS);
            assertThat(ganoEdicion).isNotEqualTo(ganoPublicacion);
            var actual = productos.obtenerProductoPorId(id);
            assertThat(actual.getNombreProducto()).isEqualTo(ganoEdicion ? "Edición concurrente" : "Edición vigente");
            assertThat(actual.getActivo()).isEqualTo(ganoEdicion);
            productos.cambiarPublicacion(id, !actual.getActivo(), actual.getRevision());
            var publicado = productos.obtenerProductoPorId(id);
            assertThat(publicado.getActivo()).isNotEqualTo(actual.getActivo());
            assertThat(publicado.getNombreProducto()).isEqualTo(actual.getNombreProducto());
            assertThat(publicado.getStock()).isEqualTo(actual.getStock());
            assertThat(publicado.getIdSubcategoria()).isEqualTo(actual.getIdSubcategoria());
        }
    }

    private boolean resultadoEscritura(Runnable escritura) {
        try {
            escritura.run();
            return true;
        } catch (org.springframework.web.server.ResponseStatusException conflicto) {
            assertThat(conflicto.getStatusCode().value()).isEqualTo(409);
            return false;
        }
    }

    @Test
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    void compraRegistraLineasYRepiteSinDescontarDeNuevo() {
        int usuario = usuarioNuevo();
        sql.update("insert into cartera(id_usuario,saldo) values (?,777.00)", usuario);
        int producto = productos.crearProducto(productoNuevo()).getIdProducto();
        var solicitud = solicitudRetiro(producto, 1);
        var cotizacion = compras.cotizar(usuario, solicitud);
        var confirmacion = confirmarDesde(usuario, solicitud, cotizacion.revisionPrecio());
        assertThat(compras.confirmar(usuario, confirmacion.pedido())).isEqualTo(confirmacion.venta());
        int id = confirmacion.venta().idVenta();
        assertThat(confirmacion.venta().estado()).isEqualTo("Pendiente");
        assertThat(confirmacion.venta().fecha()).isNotNull();
        assertThat(primero("select count(*) from detalleventa where id_venta=" + id)).isEqualTo(1);
        assertThat(primero("select id_usuario from venta where id_venta=" + id)).isEqualTo(usuario);
        assertThat(primero("select stock from producto where id_producto=" + producto)).isZero();
        assertThat(sql.queryForObject("select saldo from usuario where id_usuario=?", BigDecimal.class, usuario))
                .isEqualByComparingTo("100000.00");
        assertThat(sql.queryForObject("select saldo from cartera where id_usuario=?", BigDecimal.class, usuario))
                .isEqualByComparingTo("777.00");
        var otro = new com.shoparmas.gta.DTO.CompraDTO.Pedido(null, solicitud.idMetodoEnvio(),
                java.util.List.of(new com.shoparmas.gta.DTO.CompraDTO.Linea(producto, 2)),
                confirmacion.pedido().claveIdempotencia(), cotizacion.revisionPrecio());
        assertThatThrownBy(() -> compras.confirmar(usuario, otro)).hasMessageContaining("otro intento");
        assertThatThrownBy(() -> compras.cotizar(usuario, solicitud)).hasMessageContaining("Stock insuficiente");
    }

    @Test
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    void rechazaPrecioDesactualizadoYDireccionAjenaSinRegistrarVenta() {
        int usuario = usuarioNuevo();
        int otro = usuarioNuevo();
        int producto = productos.crearProducto(productoNuevo()).getIdProducto();
        var solicitud = solicitudRetiro(producto, 1);
        var cotizacion = compras.cotizar(usuario, solicitud);
        sql.update("update producto set precio=precio+1 where id_producto=?", producto);
        assertThatThrownBy(() -> confirmarDesde(usuario, solicitud, cotizacion.revisionPrecio()))
                .hasMessageContaining("Cambió el precio");
        assertThat(primero("select stock from producto where id_producto=" + producto)).isEqualTo(1);

        int region = sql.queryForObject("insert into region(nombre_region) values (?) returning id_region",
                Integer.class, "Prueba " + UUID.randomUUID());
        int comuna = sql.queryForObject("insert into comuna(nombre_comuna,id_region) values ('Prueba',?) returning id_comuna",
                Integer.class, region);
        int direccion = sql.queryForObject("""
                insert into direccion(id_usuario,id_comuna,calle,numero)
                values (?,?,'Calle de prueba','11') returning id_direccion
                """, Integer.class, otro, comuna);
        int envio = primero("select id_metodo_envio from metodoenvio where nombre_metodo='Despacho a domicilio'");
        var despacho = new com.shoparmas.gta.DTO.CompraDTO.Pedido(direccion, envio, solicitud.productos(), null, null);
        assertThatThrownBy(() -> compras.cotizar(usuario, despacho)).hasMessageContaining("no está disponible para tu cuenta");
        var propia = compras.cotizar(otro, despacho);
        assertThat(propia.direccion().calle()).isEqualTo("Calle de prueba");
        assertThat(primero("select count(*) from venta where id_usuario=" + usuario)).isZero();
    }

    @Test
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    void dosCompradoresCompitenPorUnaUnidad() throws Exception {
        int uno = usuarioNuevo();
        int dos = usuarioNuevo();
        int producto = productos.crearProducto(productoNuevo()).getIdProducto();
        var solicitud = solicitudRetiro(producto, 1);
        var revision = compras.cotizar(uno, solicitud).revisionPrecio();
        try (var hilos = java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var inicio = new java.util.concurrent.CyclicBarrier(2);
            java.util.concurrent.Callable<Boolean> intentoUno = () -> competir(uno, solicitud, revision, inicio);
            var primero = hilos.submit(intentoUno);
            var segundo = hilos.submit(() -> competir(dos, solicitud, revision, inicio));
            assertThat(primero.get(15, java.util.concurrent.TimeUnit.SECONDS))
                    .isNotEqualTo(segundo.get(15, java.util.concurrent.TimeUnit.SECONDS));
        }
        assertThat(primero("select count(*) from detalleventa where id_producto=" + producto)).isEqualTo(1);
        assertThat(primero("select stock from producto where id_producto=" + producto)).isZero();
    }

    @Test
    void cotizacionRechazaProductoInvalidoDuplicadoYEnvioNoDisponible() {
        int usuario = usuarioNuevo();
        var producto = productoNuevo();
        producto.setActivo(false);
        int id = productos.crearProducto(producto).getIdProducto();
        var solicitud = solicitudRetiro(id, 1);
        assertThatThrownBy(() -> compras.cotizar(usuario, solicitud)).hasMessageContaining("inactivo");
        assertThatThrownBy(() -> compras.cotizar(usuario, solicitudRetiro(Integer.MAX_VALUE, 1)))
                .hasMessageContaining("ya no existe");
        assertThatThrownBy(() -> compras.cotizar(usuario, solicitudRetiro(id, -1)))
                .hasMessageContaining("positiva");
        var duplicado = new com.shoparmas.gta.DTO.CompraDTO.Pedido(null, solicitud.idMetodoEnvio(),
                java.util.List.of(solicitud.productos().getFirst(), solicitud.productos().getFirst()), null, null);
        assertThatThrownBy(() -> compras.cotizar(usuario, duplicado)).hasMessageContaining("una sola vez");
        sql.update("update metodoenvio set activo=false");
        jpa.clear();
        assertThat(compras.metodos()).isEmpty();
        assertThatThrownBy(() -> compras.cotizar(usuario, solicitud)).hasMessageContaining("no está disponible");
    }

    @Test
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    void falloAlCrearLaSegundaLineaRevierteVentaDetallesYStock() {
        int usuario = usuarioNuevo();
        int primero = productos.crearProducto(productoNuevo()).getIdProducto();
        int segundo = productos.crearProducto(productoNuevo()).getIdProducto();
        var individual = solicitudRetiro(primero, 1);
        var doble = new com.shoparmas.gta.DTO.CompraDTO.Pedido(null, individual.idMetodoEnvio(),
                java.util.List.of(individual.productos().getFirst(),
                        new com.shoparmas.gta.DTO.CompraDTO.Linea(segundo, 1)), null, null);
        var revision = compras.cotizar(usuario, doble).revisionPrecio();
        sql.execute("alter table detalleventa add constraint falla_detalle_it check (id_producto <> " + segundo + ")");
        try {
            assertThatThrownBy(() -> confirmarDesde(usuario, doble, revision))
                    .isInstanceOf(DataIntegrityViolationException.class);
            assertThat(primero("select count(*) from venta where id_usuario=" + usuario)).isZero();
            assertThat(primero("select count(*) from detalleventa where id_producto in (" + primero + "," + segundo + ")")).isZero();
            assertThat(primero("select sum(stock) from producto where id_producto in (" + primero + "," + segundo + ")")).isEqualTo(2);
        } finally {
            sql.execute("alter table detalleventa drop constraint falla_detalle_it");
        }
    }

    private boolean competir(int usuario, com.shoparmas.gta.DTO.CompraDTO.Pedido solicitud, String revision,
            java.util.concurrent.CyclicBarrier inicio) throws Exception {
        inicio.await(10, java.util.concurrent.TimeUnit.SECONDS);
        try {
            confirmarDesde(usuario, solicitud, revision);
            return true;
        } catch (com.shoparmas.gta.service.CompraService.CompraRechazada error) {
            assertThat(error.codigo()).isEqualTo("STOCK_INSUFICIENTE");
            return false;
        }
    }

    private com.shoparmas.gta.DTO.CompraDTO.Pedido solicitudRetiro(int producto, int cantidad) {
        int metodo = primero("select id_metodo_envio from metodoenvio where nombre_metodo='Retiro en tienda'");
        return new com.shoparmas.gta.DTO.CompraDTO.Pedido(null, metodo,
                java.util.List.of(new com.shoparmas.gta.DTO.CompraDTO.Linea(producto, cantidad)), null, null);
    }

    private CompraRegistrada confirmarDesde(int usuario, com.shoparmas.gta.DTO.CompraDTO.Pedido solicitud,
            String revision) {
        var pedido = new com.shoparmas.gta.DTO.CompraDTO.Pedido(solicitud.idDireccion(), solicitud.idMetodoEnvio(),
                solicitud.productos(), UUID.randomUUID(), revision);
        return new CompraRegistrada(pedido, compras.confirmar(usuario, pedido));
    }

    private record CompraRegistrada(com.shoparmas.gta.DTO.CompraDTO.Pedido pedido,
            com.shoparmas.gta.DTO.CompraDTO.Confirmacion venta) {}

    private ProductoDTO productoNuevo() {
        ProductoDTO dto = new ProductoDTO();
        dto.setNombreProducto("Producto de integración");
        dto.setSlug("pg-it-" + UUID.randomUUID());
        dto.setPrecio(BigDecimal.TEN);
        dto.setIdEstadoArma(primero("select min(id_estado_arma) from estadoarma"));
        dto.setIdSubcategoria(primero("select min(id_subcategoria) from subcategoria"));
        dto.setPuntosRp(0);
        dto.setStock(1);
        dto.setDano((byte) 0);
        dto.setPrecisionArma((byte) 0);
        dto.setAlcance((byte) 0);
        dto.setEsDrop(false);
        dto.setActivo(true);
        return dto;
    }

    private int usuarioNuevo() {
        return usuarios.registrarUsuario(new RegistroSolicitud("Usuario IT", correoNuevo(),
                "Clave-ficticia-" + UUID.randomUUID())).getIdUsuario();
    }

    private String correoNuevo() {
        return UUID.randomUUID() + "@example.test";
    }

    private int direccion(int usuario, int comuna) {
        return primero("""
                insert into direccion(id_usuario,id_comuna,calle,numero) values (?,?,'Calle IT','1')
                returning id_direccion
                """, usuario, comuna);
    }

    private int venta(int usuario, Integer direccion) {
        return primero("""
                insert into venta(id_usuario,id_direccion,id_estado_venta,id_metodo_envio,subtotal,total)
                values (?, ?, (select min(id_estado_venta) from estadoventa),
                    (select min(id_metodo_envio) from metodoenvio),10,10) returning id_venta
                """, usuario, direccion);
    }

    private int detalle(int venta, int producto) {
        return primero("""
                insert into detalleventa(id_venta,id_producto,cantidad,precio_unitario,subtotal)
                values (?,?,1,10,10) returning id_detalle_venta
                """, venta, producto);
    }

    private int primero(String query, Object... parameters) {
        return sql.queryForObject(query, Integer.class, parameters);
    }

    private void assertSqlState(String state, Runnable statement) {
        assertThatThrownBy(statement::run).isInstanceOfSatisfying(DataIntegrityViolationException.class,
                error -> assertThat(((SQLException) error.getMostSpecificCause()).getSQLState()).isEqualTo(state));
    }
}
