package app;

import conexion.JpaUtil;
import dao.orm.ClienteDAOOrm;
import dao.orm.TransaccionesORM;
import jakarta.persistence.EntityManager;
import modelo.orm.ClienteEntidad;

import java.util.UUID;

/**
 * Clase destinada a realizar pruebas sobre las transacciones
 * gestionadas mediante JPA e Hibernate.
 *
 * Permite comprobar el funcionamiento de:
 *
 * - BEGIN: inicio de una transacción.
 * - COMMIT: confirmación de los cambios.
 * - ROLLBACK: cancelación de los cambios.
 * - Atomicidad: todas las operaciones se realizan o ninguna.
 */
public class PruebaTransAccionesORM {

    public static void main(String[] args) {

        try {

            // Descomentar la prueba que queremos ejecutar.

            // pruebaCommitInsertar();

            // pruebaRollbackEmailDuplicado();

            // pruebaCommitMultiple();

            pruebaRollbackMultiple();

        } catch (RuntimeException e) {

            // Capturamos cualquier excepción no controlada
            // durante la ejecución de las pruebas.
            System.err.println(
                    "Error en la prueba: " + e.getMessage()
            );

        } finally {

            // Cerramos la factoría de EntityManager
            // independientemente del resultado de la prueba.
            JpaUtil.cerrar();
        }
    }


    /**
     * PRUEBA 1: COMMIT DE UNA INSERCIÓN.
     *
     * Insertamos un cliente con datos válidos y comprobamos
     * que se ha almacenado correctamente en la base de datos.
     */
    public static void pruebaCommitInsertar() {

        System.out.println("\n--- PRUEBA 1: COMMIT INSERTAR ---");

        // Creamos el objeto DAO que permite realizar
        // operaciones sobre la entidad ClienteEntidad.
        ClienteDAOOrm dao = new ClienteDAOOrm();

        // Generamos un email único para poder ejecutar
        // la prueba varias veces sin provocar duplicados.
        String email = "commit." + UUID.randomUUID()
                + "@prueba.com";

        // Creamos una entidad nueva.
        // El ID es null porque lo generará la base de datos.
        ClienteEntidad cliente = new ClienteEntidad(
                null,
                true,
                email,
                "Prueba Cliente"
        );

        System.out.println("Antes de insertar");
        System.out.println("ID: " + cliente.getId());

        // El DAO inicia una transacción, realiza la inserción
        // y ejecuta COMMIT si no se produce ningún error.
        dao.insertar(cliente);

        // Hibernate asigna a la entidad el ID generado.
        System.out.println("Después de insertar");
        System.out.println("ID: " + cliente.getId());
        System.out.println("Email: " + cliente.getEmail());

        // Realizamos una nueva consulta a la base de datos
        // para comprobar que la inserción se ha confirmado.
        ClienteEntidad recuperado = dao.buscar(cliente.getId());

        System.out.println(
                "Cliente recuperado: " + (recuperado != null)
        );
    }


    /**
     * PRUEBA 2: ROLLBACK POR EMAIL DUPLICADO.
     *
     * Intentamos insertar dos clientes con el mismo email
     * utilizando dos transacciones independientes.
     *
     * La primera inserción debe confirmarse.
     * La segunda debe cancelarse.
     */
    public static void pruebaRollbackEmailDuplicado() {

        System.out.println("\n--- PRUEBA 2: EMAIL DUPLICADO ---");

        ClienteDAOOrm dao = new ClienteDAOOrm();

        // Generamos un email que utilizaremos en ambos clientes.
        String email = "duplicado." + UUID.randomUUID()
                + "@prueba.com";

        ClienteEntidad cliente1 = new ClienteEntidad(
                null,
                true,
                email,
                "Prueba Cliente 1"
        );

        // PRIMERA TRANSACCIÓN.
        // Esta inserción es válida y se ejecuta COMMIT.
        dao.insertar(cliente1);

        System.out.println("Primer cliente insertado");
        System.out.println("ID: " + cliente1.getId());

        // Creamos un segundo cliente con el mismo email.
        ClienteEntidad cliente2 = new ClienteEntidad(
                null,
                true,
                email,
                "Prueba Cliente 2"
        );

        try {

            // SEGUNDA TRANSACCIÓN.
            // PostgreSQL no permite repetir el email debido
            // a la restricción UNIQUE de la tabla cliente.
            dao.insertar(cliente2);

            // Si llegamos aquí, la prueba no ha funcionado
            // como esperábamos.
            System.err.println(
                    "ERROR: se ha permitido insertar un email duplicado"
            );

        } catch (RuntimeException e) {

            // La excepción provoca que TransaccionesORM
            // cancele la segunda transacción si sigue activa.
            System.out.println("Inserción duplicada cancelada");
            System.out.println(e.getMessage());
        }

        // Comprobamos que el primer cliente sigue existiendo.
        // Su transacción ya había sido confirmada.
        ClienteEntidad recuperado = dao.buscar(cliente1.getId());

        System.out.println(
                "Primer cliente recuperado: " + (recuperado != null)
        );

        // Consultamos cuántos clientes existen con ese email.
        // El resultado esperado es 1.
        long cantidad = contarClientesPorEmail(email);

        System.out.println(
                "Clientes almacenados con ese email: " + cantidad
        );

        System.out.println(
                "Prueba superada: "
                        + (recuperado != null && cantidad == 1)
        );
    }


    /**
     * PRUEBA 3: COMMIT DE MÚLTIPLES OPERACIONES.
     *
     * Insertamos dos clientes diferentes utilizando
     * una única transacción.
     *
     * Si ambas inserciones son correctas, se ejecutará
     * un único COMMIT que confirmará las dos operaciones.
     */
    public static void pruebaCommitMultiple() {

        System.out.println("\n--- PRUEBA 3: COMMIT MÚLTIPLE ---");

        ClienteDAOOrm dao = new ClienteDAOOrm();

        // Generamos un identificador único para la prueba.
        String codigo = UUID.randomUUID().toString();

        // Los clientes tienen emails diferentes.
        ClienteEntidad cliente1 = new ClienteEntidad(
                null,
                true,
                "multiple1." + codigo + "@prueba.com",
                "Cliente Múltiple 1"
        );

        ClienteEntidad cliente2 = new ClienteEntidad(
                null,
                true,
                "multiple2." + codigo + "@prueba.com",
                "Cliente Múltiple 2"
        );

        // Ejecutamos ambas inserciones dentro de una
        // misma transacción y con el mismo EntityManager.
        TransaccionesORM.ejecutar(em -> {

            System.out.println("Insertando primer cliente");

            // Incorporamos el primer cliente al contexto
            // de persistencia.
            em.persist(cliente1);

            System.out.println("Insertando segundo cliente");

            // Incorporamos el segundo cliente al mismo
            // contexto de persistencia.
            em.persist(cliente2);

            // Sincronizamos el contexto de persistencia
            // con la base de datos.
            // FLUSH no equivale a COMMIT.
            em.flush();

            System.out.println("Inserciones realizadas");

            // Devolvemos null porque esta operación
            // no necesita devolver ningún resultado.
            return null;
        });

        // Al finalizar correctamente ejecutar(),
        // la transacción habrá sido confirmada.
        System.out.println("Transacción confirmada");

        // Consultamos los dos clientes utilizando el DAO.
        ClienteEntidad recuperado1 = dao.buscar(cliente1.getId());
        ClienteEntidad recuperado2 = dao.buscar(cliente2.getId());

        System.out.println(
                "Primer cliente almacenado: " + (recuperado1 != null)
        );

        System.out.println(
                "Segundo cliente almacenado: " + (recuperado2 != null)
        );

        System.out.println(
                "Prueba superada: "
                        + (recuperado1 != null && recuperado2 != null)
        );
    }


    /**
     * PRUEBA 4: ROLLBACK DE MÚLTIPLES OPERACIONES.
     *
     * Intentamos insertar dos clientes con el mismo email
     * dentro de una única transacción.
     *
     * Aunque la primera inserción sea válida, el error
     * de la segunda debe cancelar toda la transacción.
     *
     * Ninguno de los dos clientes debe quedar almacenado.
     */
    public static void pruebaRollbackMultiple() {

        System.out.println("\n--- PRUEBA 4: ROLLBACK MÚLTIPLE ---");

        // Ambos clientes tendrán el mismo email.
        String email = "rollback." + UUID.randomUUID()
                + "@prueba.com";

        ClienteEntidad cliente1 = new ClienteEntidad(
                null,
                true,
                email,
                "Cliente Rollback 1"
        );

        ClienteEntidad cliente2 = new ClienteEntidad(
                null,
                true,
                email,
                "Cliente Rollback 2"
        );

        boolean errorDetectado = false;

        try {

            // Iniciamos una única transacción para
            // realizar las dos inserciones.
            TransaccionesORM.ejecutar(em -> {

                System.out.println("Insertando primer cliente");

                // La primera inserción es válida.
                em.persist(cliente1);

                // Forzamos la sincronización con la base de datos.
                // El INSERT se habrá ejecutado, pero todavía
                // no se ha confirmado la transacción.
                em.flush();

                System.out.println(
                        "Primer cliente insertado correctamente"
                );

                System.out.println("ID: " + cliente1.getId());

                System.out.println("Insertando segundo cliente");

                // El segundo cliente tiene el mismo email.
                // Se producirá una excepción por la restricción
                // UNIQUE durante persist() o flush().
                em.persist(cliente2);

                em.flush();

                // Si se produce la excepción, esta línea
                // no llegará a ejecutarse.
                return null;
            });

            System.err.println(
                    "ERROR: la transacción no debería confirmarse"
            );

        } catch (RuntimeException e) {

            errorDetectado = true;

            // TransaccionesORM habrá gestionado la cancelación
            // de la transacción antes de propagar la excepción.
            System.out.println("Error detectado durante la transacción");

            System.out.println("Transacción cancelada");

            System.out.println(e.getMessage());
        }

        // Abrimos un nuevo EntityManager para comprobar
        // el estado real de la base de datos.
        long cantidad = contarClientesPorEmail(email);

        System.out.println(
                "Clientes almacenados con ese email: " + cantidad
        );

        // Si la transacción se ha cancelado correctamente,
        // no debe existir ninguno de los dos clientes.
        System.out.println(
                "Prueba superada: "
                        + (errorDetectado && cantidad == 0)
        );
    }


    /**
     * MÉTODO AUXILIAR.
     *
     * Cuenta cuántos clientes existen en la base de datos
     * con un determinado email.
     *
     * Utilizamos JPQL y un nuevo EntityManager para consultar
     * los datos almacenados después de cada transacción.
     *
     * @param email Email que queremos buscar.
     * @return Número de clientes encontrados.
     */
    private static long contarClientesPorEmail(String email) {

        try (EntityManager em = JpaUtil.abrir()) {

            return em.createQuery(
                            "SELECT COUNT(c) FROM ClienteEntidad c "
                                    + "WHERE c.email = :email",
                            Long.class
                    )
                    .setParameter("email", email)
                    .getSingleResult();
        }
    }
}