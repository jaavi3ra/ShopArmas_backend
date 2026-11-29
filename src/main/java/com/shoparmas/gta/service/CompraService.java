package com.shoparmas.gta.service;

import com.shoparmas.gta.DTO.CompraDTO.*;
import com.shoparmas.gta.model.*;
import com.shoparmas.gta.repository.*;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

@Service
public class CompraService {
    private final UsuarioRepository usuarios;
    private final DireccionRepository direcciones;
    private final MetodoEnvioRepository envios;
    private final EstadoVentaRepository estados;
    private final ProductoRepository productos;
    private final VentaRepository ventas;
    private final DetalleVentaRepository detalles;
    private final EntityManager jpa;
    private final ObjectMapper json;

    public CompraService(UsuarioRepository usuarios, DireccionRepository direcciones,
            MetodoEnvioRepository envios, EstadoVentaRepository estados, ProductoRepository productos,
            VentaRepository ventas, DetalleVentaRepository detalles, EntityManager jpa, ObjectMapper json) {
        this.usuarios = usuarios;
        this.direcciones = direcciones;
        this.envios = envios;
        this.estados = estados;
        this.productos = productos;
        this.ventas = ventas;
        this.detalles = detalles;
        this.jpa = jpa;
        this.json = json;
    }

    @Transactional(readOnly = true)
    public List<Envio> metodos() {
        return envios.findAllByActivoTrueOrderByIdMetodoEnvioAsc().stream().map(this::envio).toList();
    }

    @Transactional(readOnly = true)
    public Cotizacion cotizar(int usuario, Pedido pedido) {
        return preparar(usuario, pedido, cantidades(pedido), false).cotizacion();
    }

    @Transactional
    public Confirmacion confirmar(int idUsuario, Pedido pedido) {
        if (pedido.claveIdempotencia() == null || pedido.revisionPrecio() == null) {
            throw error(HttpStatus.BAD_REQUEST, "COTIZACION_REQUERIDA", "Revisa la cotización antes de confirmar.");
        }
        var cantidades = cantidades(pedido);
        var huella = hash(Arrays.asList(pedido.idDireccion(), pedido.idMetodoEnvio(), cantidades, pedido.revisionPrecio()));

        // Serializa reintentos del mismo comprador antes de consultar la clave persistente.
        var comprador = usuarios.bloquearComprador(idUsuario)
                .orElseThrow(() -> error(HttpStatus.UNAUTHORIZED, "COMPRADOR_INVALIDO", "La cuenta no está disponible."));
        var existente = ventas.findByUsuario_IdUsuarioAndClaveCompra(idUsuario, pedido.claveIdempotencia());
        if (existente.isPresent()) {
            var anterior = existente.get();
            if (!huella.equals(anterior.getHuellaCompra())) {
                throw error(HttpStatus.CONFLICT, "CLAVE_REUTILIZADA", "La clave pertenece a otro intento de compra.");
            }
            return json.readValue(anterior.getConfirmacionCompra(), Confirmacion.class);
        }

        var preparada = preparar(idUsuario, pedido, cantidades, true);
        var cotizacion = preparada.cotizacion();
        if (!cotizacion.revisionPrecio().equals(pedido.revisionPrecio())) {
            throw error(HttpStatus.CONFLICT, "PRECIO_CAMBIO", "Cambió el precio o la entrega. Revisa la cotización actualizada.");
        }
        var pendiente = estados.findByNombreEstado("Pendiente")
                .orElseThrow(() -> error(HttpStatus.SERVICE_UNAVAILABLE, "ESTADO_NO_DISPONIBLE",
                        "No está disponible el estado inicial de la venta."));
        var venta = ventas.save(Venta.builder().usuario(comprador).direccion(preparada.direccion())
                .metodoEnvio(preparada.metodo()).estadoVenta(pendiente).subtotal(cotizacion.subtotal())
                .costoEnvio(cotizacion.envio().costo()).total(cotizacion.total())
                .claveCompra(pedido.claveIdempotencia()).huellaCompra(huella).build());

        for (Detalle linea : cotizacion.productos()) {
            var producto = preparada.productos().get(linea.idProducto());
            detalles.save(DetalleVenta.builder().venta(venta).producto(producto).cantidad(linea.cantidad())
                    .precioUnitario(linea.precioUnitario()).subtotal(linea.subtotal()).build());
            producto.setStock(producto.getStock() - linea.cantidad());
        }
        jpa.flush();
        jpa.refresh(venta);
        var confirmacion = new Confirmacion(venta.getIdVenta(), pendiente.getNombreEstado(),
                venta.getFechaVenta(), cotizacion);
        venta.setConfirmacionCompra(json.writeValueAsString(confirmacion));
        return confirmacion;
    }

    private Preparada preparar(int usuario, Pedido pedido, SortedMap<Integer, Integer> cantidades, boolean bloquear) {
        var metodo = envios.findById(pedido.idMetodoEnvio()).filter(m -> Boolean.TRUE.equals(m.getActivo()))
                .orElseThrow(() -> error(HttpStatus.BAD_REQUEST, "ENVIO_INVALIDO", "El método de envío no está disponible."));
        var envio = envio(metodo);
        Direccion direccion = null;
        if (pedido.idDireccion() != null) {
            direccion = direcciones.findByIdDireccionAndUsuario_IdUsuario(pedido.idDireccion(), usuario)
                    .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "DIRECCION_INVALIDA",
                            "La dirección seleccionada no está disponible para tu cuenta."));
        } else if (envio.requiereDireccion()) {
            throw error(HttpStatus.BAD_REQUEST, "DIRECCION_REQUERIDA", "Selecciona una dirección de entrega.");
        }

        var registros = new LinkedHashMap<Integer, Producto>();
        var lineas = new ArrayList<Detalle>();
        var subtotal = BigDecimal.ZERO;
        for (var linea : cantidades.entrySet()) {
            int id = linea.getKey();
            int cantidad = linea.getValue();
            var producto = (bloquear ? productos.bloquearParaCompra(id) : productos.findById(id))
                    .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "PRODUCTO_INEXISTENTE",
                            "Un producto del carrito ya no existe."));
            if (!Boolean.TRUE.equals(producto.getActivo())) {
                throw error(HttpStatus.CONFLICT, "PRODUCTO_INACTIVO", "Un producto del carrito está inactivo.");
            }
            if (producto.getStock() < cantidad) {
                throw error(HttpStatus.CONFLICT, "STOCK_INSUFICIENTE",
                        "Stock insuficiente para " + producto.getNombreProducto() + ".");
            }
            var importe = producto.getPrecio().multiply(BigDecimal.valueOf(cantidad));
            subtotal = subtotal.add(importe);
            lineas.add(new Detalle(id, producto.getNombreProducto(), cantidad, producto.getPrecio(), importe));
            registros.put(id, producto);
        }
        var total = subtotal.add(envio.costo());
        if (total.compareTo(new BigDecimal("9999999999.99")) > 0) {
            throw error(HttpStatus.BAD_REQUEST, "TOTAL_EXCEDIDO", "El importe excede el máximo admitido.");
        }
        var entrega = direccion == null ? null : new Entrega(direccion.getIdDireccion(), direccion.getCalle(),
                direccion.getNumero(), direccion.getDepartamento(), direccion.getComuna().getNombreComuna(),
                direccion.getCodigoPostal(), direccion.getReferencia());
        var revision = hash(Arrays.asList(entrega, envio, lineas));
        return new Preparada(direccion, metodo, registros,
                new Cotizacion(lineas, subtotal, total, entrega, envio, revision));
    }

    private SortedMap<Integer, Integer> cantidades(Pedido pedido) {
        var cantidades = new TreeMap<Integer, Integer>();
        for (Linea linea : pedido.productos()) {
            if (linea.cantidad() == null || linea.cantidad() <= 0) {
                throw error(HttpStatus.BAD_REQUEST, "CANTIDAD_INVALIDA", "La cantidad debe ser positiva.");
            }
            if (cantidades.putIfAbsent(linea.idProducto(), linea.cantidad()) != null) {
                throw error(HttpStatus.BAD_REQUEST, "PRODUCTO_DUPLICADO", "Cada producto debe aparecer una sola vez.");
            }
        }
        return cantidades;
    }

    private Envio envio(MetodoEnvio metodo) {
        boolean retiro = "Retiro en tienda".equals(metodo.getNombreMetodo());
        return new Envio(metodo.getIdMetodoEnvio(), metodo.getNombreMetodo(), metodo.getCosto(), !retiro);
    }

    private String hash(Object contenido) {
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(json.writeValueAsString(contenido)
                    .getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException fallo) {
            throw new IllegalStateException(fallo);
        }
    }

    private record Preparada(Direccion direccion, MetodoEnvio metodo, Map<Integer, Producto> productos,
            Cotizacion cotizacion) {}

    public static final class CompraRechazada extends ResponseStatusException {
        private final String codigo;

        CompraRechazada(HttpStatus estado, String codigo, String mensaje) {
            super(estado, mensaje);
            this.codigo = codigo;
        }

        public String codigo() { return codigo; }
    }

    private CompraRechazada error(HttpStatus estado, String codigo, String mensaje) {
        return new CompraRechazada(estado, codigo, mensaje);
    }
}
