package org.example.jpa;

import jakarta.persistence.EntityManager;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.JpaVendorAdapter;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.util.List;
import java.util.Properties;
import java.util.Random;

@SpringBootApplication
public class JpaTransactionMain {
    public static void main(String[] args) {
        ApplicationContext context = new AnnotationConfigApplicationContext("org.example.jpa");

        EntityManager entityManager = context.getBean(EntityManager.class);
        TransactionTemplate transactionTemplate = context.getBean(TransactionTemplate.class);

        List<User> users = List.of(
            new User("John Doe" + new Random().nextInt(), "Test"),
            new User("Jane Doe" + new Random().nextInt(), "Test"),
            new User("Jane Doe" + new Random().nextInt(), "Test")
        );
//        insertUser(entityManager, transactionTemplate, users.get(0));
//        insertMultipleUsers(entityManager, transactionTemplate, users);
//        insertWithTransaction(entityManager, transactionTemplate, users);
//        insertWithTransactionRollback(entityManager, transactionTemplate, users);
//        testReadNotCommited(entityManager, transactionTemplate, users);
//        notDirtyRead(entityManager, transactionTemplate);
//        dirtyRead(entityManager, transactionTemplate);
//        repeatableRead(entityManager, transactionTemplate);
//        notRepeatableRead(entityManager, transactionTemplate);
//        phantomRead(entityManager, transactionTemplate);
//        notPhantomRead(entityManager, transactionTemplate);
//        anomalyExample(entityManager, transactionTemplate);
//        notAnomalyExample(entityManager, transactionTemplate);

//        propagationRequired(entityManager, transactionTemplate);
//        propagationSupport(entityManager, transactionTemplate);
        propagationRequiredNew(entityManager, transactionTemplate);

//        countUsers(entityManager);
        printUsers(entityManager);
        clearUsers(entityManager, transactionTemplate);
        clearUsers(entityManager, transactionTemplate);
    }

    static void clearUsers(EntityManager entityManager, TransactionTemplate transactionTemplate) {
        transactionTemplate.execute(status -> {
            entityManager.createQuery("DELETE FROM User").executeUpdate();
            return null;
        });
    }

    static void printUsers(EntityManager entityManager) {
        entityManager.createQuery("SELECT u FROM User u", User.class)
            .getResultList()
            .forEach(System.out::println);
    }

    static void countUsers(EntityManager entityManager) {
        System.out.println(entityManager.createQuery("SELECT COUNT(u) FROM User u", Long.class).getSingleResult());
    }

    static void concatUsersName(EntityManager entityManager) {
        System.out.println(entityManager.createNativeQuery("SELECT string_agg(name, ', ') FROM users").getSingleResult());
    }

    static User findByName(EntityManager entityManager, String name) {
        return entityManager.createQuery("SELECT u FROM User u WHERE u.name = :name", User.class)
            .setParameter("name", name)
            .getSingleResult();
    }

    static void insertUser(EntityManager entityManager, TransactionTemplate transactionTemplate, User user) {
        transactionTemplate.execute(status -> {
            entityManager.persist(user);
            return null;
        });
    }

    static void insertMultipleUsers(EntityManager entityManager,
                                    TransactionTemplate transactionTemplate,
                                    List<User> users) {
        transactionTemplate.execute(status -> {
            users.forEach(entityManager::persist);
            return null;
        });
    }

    static void insertWithTransaction(EntityManager entityManager,
                                      TransactionTemplate transactionTemplate,
                                      List<User> users) {
        transactionTemplate.execute(status -> {
            users.forEach(user -> {
                entityManager.persist(user);
                entityManager.flush();
                printUsers(entityManager);
                System.out.println("-----------");
            });
            return null;
        });
    }

    static void insertWithTransactionRollback(EntityManager entityManager,
                                              TransactionTemplate transactionTemplate,
                                              List<User> users) {
        transactionTemplate.execute(status -> {
            users.forEach(user -> {
                entityManager.persist(user);
                entityManager.flush();
                printUsers(entityManager);
                System.out.println("-----------");
                status.setRollbackOnly();
            });
            return null;
        });
    }

    static void testReadNotCommited(EntityManager entityManager,
                                    TransactionTemplate transactionTemplate,
                                    List<User> users) {
        Thread threadInsert = Thread.startVirtualThread(() -> {
            transactionTemplate.execute(status -> {
                users.forEach(user -> {
                    entityManager.persist(user);
                    entityManager.flush();
                    sleep(1_000);
                });
                return null;
            });
        });
        Thread.startVirtualThread(() -> {
            while (threadInsert.isAlive()) {
                countUsers(entityManager);
                sleep(100);
            }
        });

        try {
            threadInsert.join();
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }
    }

    static void notDirtyRead(EntityManager entityManager,
                             TransactionTemplate transactionTemplate) {
        insertUser(entityManager, transactionTemplate, new User("Luci", "Test"));
        Thread thread1 = Thread.startVirtualThread(() -> {
            transactionTemplate.execute(status -> {
                User user = findByName(entityManager, "Luci");
                user.setName("Luci Test");
                entityManager.flush();
                sleep(3_000);
                status.setRollbackOnly();
                return null;
            });
        });
        Thread thread2 = Thread.startVirtualThread(() -> {
            transactionTemplate.execute(status -> {
                sleep(1_000);
                printUsers(entityManager);
                return null;
            });
        });

        try {
            thread1.join();
            thread2.join();
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }
    }

    static void dirtyRead(EntityManager entityManager,
                          TransactionTemplate transactionTemplate) {
        transactionTemplate.setIsolationLevel(TransactionDefinition.ISOLATION_READ_UNCOMMITTED);
        insertUser(entityManager, transactionTemplate, new User("Luci", "Test"));
        Thread thread1 = Thread.startVirtualThread(() -> {
            transactionTemplate.execute(status -> {
                User user = findByName(entityManager, "Luci");
                user.setName("Luci Test");
                entityManager.flush();
                sleep(3_000);
                status.setRollbackOnly();
                return null;
            });
        });
        Thread thread2 = Thread.startVirtualThread(() -> {
            sleep(1_000);
            printUsers(entityManager);
        });

        try {
            thread1.join();
            thread2.join();
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }
    }

    static void repeatableRead(EntityManager entityManager,
                               TransactionTemplate transactionTemplate) {
        insertUser(entityManager, transactionTemplate, new User("Luci", "Test"));
        Thread thread1 = Thread.startVirtualThread(() -> {
            sleep(1_000);
            transactionTemplate.execute(status -> {
                System.out.println("Start thread 1");
                User user = findByName(entityManager, "Luci");
                user.setName(user.getName() + " Test");
                entityManager.flush();
                return null;
            });
            System.out.println("Finish thread 1");
        });
        Thread thread2 = Thread.startVirtualThread(() -> {
            transactionTemplate.execute(status -> {
                System.out.println("Start thread 2");
                printUsers(entityManager);
                sleep(3_000);
                printUsers(entityManager);
                return null;
            });
            System.out.println("Finish thread 2");
        });

        try {
            thread1.join();
            thread2.join();
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }
    }

    static void notRepeatableRead(EntityManager entityManager,
                                  TransactionTemplate transactionTemplate) {
        transactionTemplate.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
        insertUser(entityManager, transactionTemplate, new User("Luci", "Test"));
        Thread thread1 = Thread.startVirtualThread(() -> {
            sleep(1_000);
            transactionTemplate.execute(status -> {
                System.out.println("Start thread 1");
                User user = findByName(entityManager, "Luci");
                user.setName(user.getName() + " Test");
                entityManager.flush();
                return null;
            });
            System.out.println("Finish thread 1");
        });
        Thread thread2 = Thread.startVirtualThread(() -> {
            transactionTemplate.execute(status -> {
                System.out.println("Start thread 2");
                printUsers(entityManager);
                sleep(3_000);
                printUsers(entityManager);
                return null;
            });
            System.out.println("Finish thread 2");
        });

        try {
            thread1.join();
            thread2.join();
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }
    }

    static void phantomRead(EntityManager entityManager,
                            TransactionTemplate transactionTemplate) {
        insertUser(entityManager, transactionTemplate, new User("Luci", "Test"));
        Thread thread1 = Thread.startVirtualThread(() -> {
            sleep(1_000);
            transactionTemplate.execute(status -> {
                System.out.println("Start thread 1");
                entityManager.persist(new User("Mark", "Test"));
                return null;
            });
            System.out.println("Finish thread 1");
        });
        Thread thread2 = Thread.startVirtualThread(() -> {
            transactionTemplate.execute(status -> {
                System.out.println("Start thread 2");
                concatUsersName(entityManager);
                sleep(3_000);
                concatUsersName(entityManager);
                return null;
            });
            System.out.println("Finish thread 2");
        });

        try {
            thread1.join();
            thread2.join();
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }
    }

    static void notPhantomRead(EntityManager entityManager,
                               TransactionTemplate transactionTemplate) {
        transactionTemplate.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
        insertUser(entityManager, transactionTemplate, new User("Luci", "Test"));
        Thread thread1 = Thread.startVirtualThread(() -> {
            sleep(1_000);
            transactionTemplate.execute(status -> {
                System.out.println("Start thread 1");
                entityManager.persist(new User("Mark", "Test"));
                return null;
            });
            System.out.println("Finish thread 1");
        });
        Thread thread2 = Thread.startVirtualThread(() -> {
            transactionTemplate.execute(status -> {
                System.out.println("Start thread 2");
                concatUsersName(entityManager);
                sleep(3_000);
                concatUsersName(entityManager);
                return null;
            });
            System.out.println("Finish thread 2");
        });

        try {
            thread1.join();
            thread2.join();
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }
    }

    static void anomalyExample(EntityManager entityManager,
                               TransactionTemplate transactionTemplate) {
        seedCalculator(entityManager, transactionTemplate);
        try {
            transactionTemplate.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
            Thread thread1 = Thread.startVirtualThread(() -> {
                transactionTemplate.execute(status -> {
                    System.out.println("Start thread 1");
                    sumByClass(entityManager, 1);
                    sleep(2_000);
                    entityManager.persist(new Calculator(2, 30));
                    return null;
                });
                System.out.println("Finish thread 1");
            });
            Thread thread2 = Thread.startVirtualThread(() -> {
                transactionTemplate.execute(status -> {
                    System.out.println("Start thread 2");
                    sumByClass(entityManager, 2);
                    sleep(2_000);
                    entityManager.persist(new Calculator(1, 300));
                    return null;
                });
                System.out.println("Finish thread 2");
            });

            try {
                thread1.join();
                thread2.join();
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
        printCalculator(entityManager);
        clearCalculator(entityManager, transactionTemplate);
    }

    static void notAnomalyExample(EntityManager entityManager,
                                  TransactionTemplate transactionTemplate) {
        seedCalculator(entityManager, transactionTemplate);
        try {
            transactionTemplate.setIsolationLevel(TransactionDefinition.ISOLATION_SERIALIZABLE);
            Thread thread1 = Thread.startVirtualThread(() -> {
                sleep(1_000);
                transactionTemplate.execute(status -> {
                    System.out.println("Start thread 1");
                    sumByClass(entityManager, 1);
                    sleep(2_000);
                    entityManager.persist(new Calculator(2, 30));
                    return null;
                });
                System.out.println("Finish thread 1");
            });
            Thread thread2 = Thread.startVirtualThread(() -> {
                sleep(1_000);
                transactionTemplate.execute(status -> {
                    System.out.println("Start thread 2");
                    sumByClass(entityManager, 2);
                    sleep(2_000);
                    entityManager.persist(new Calculator(1, 300));
                    return null;
                });
                System.out.println("Finish thread 2");
            });

            try {
                thread1.join();
                thread2.join();
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
        printCalculator(entityManager);
        clearCalculator(entityManager, transactionTemplate);
    }

    static void seedCalculator(EntityManager entityManager, TransactionTemplate transactionTemplate) {
        transactionTemplate.execute(status -> {
            entityManager.createQuery("DELETE FROM Calculator").executeUpdate();
            entityManager.persist(new Calculator(1, 10));
            entityManager.persist(new Calculator(1, 20));
            entityManager.persist(new Calculator(2, 100));
            entityManager.persist(new Calculator(2, 200));
            return null;
        });
    }

    static void sumByClass(EntityManager entityManager, int classId) {
        System.out.println(entityManager.createQuery(
                "SELECT SUM(c.value) FROM Calculator c WHERE c.classId = :classId", Long.class)
            .setParameter("classId", classId)
            .getSingleResult());
    }

    static void printCalculator(EntityManager entityManager) {
        entityManager.createQuery("SELECT c FROM Calculator c", Calculator.class)
            .getResultList()
            .forEach(calculator -> System.out.println(calculator.getClassId() + " " + calculator.getValue()));
    }

    static void clearCalculator(EntityManager entityManager, TransactionTemplate transactionTemplate) {
        transactionTemplate.execute(status -> {
            entityManager.createQuery("DELETE FROM Calculator").executeUpdate();
            return null;
        });
    }

    static void propagationRequired(EntityManager entityManager,
                                    TransactionTemplate transactionTemplate) {
        Thread threadInsert = Thread.startVirtualThread(() -> {
            transactionTemplate.execute(status -> {
                entityManager.persist(new User("Luci", "Test"));
                entityManager.flush();
                sleep(2_000);
                transactionTemplate.execute(status2 -> {
                    entityManager.persist(new User("Mark", "Test"));
                    entityManager.flush();
                    return null;
                });
                sleep(2_000);
                return null;
            });
        });
        Thread.startVirtualThread(() -> {
            while (threadInsert.isAlive()) {
                countUsers(entityManager);
                sleep(100);
            }
        });

        try {
            threadInsert.join();
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }
    }

    static void propagationSupport(EntityManager entityManager,
                                   TransactionTemplate transactionTemplate) {
        Thread threadInsert = Thread.startVirtualThread(() -> {
            transactionTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_SUPPORTS);
            transactionTemplate.execute(status -> {
                entityManager.persist(new User("Luci", "Test"));
                sleep(2_000);
                entityManager.persist(new User("Mark", "Test"));
                sleep(2_000);
                return null;
            });
        });
        Thread.startVirtualThread(() -> {
            while (threadInsert.isAlive()) {
                countUsers(entityManager);
                sleep(100);
            }
        });

        try {
            threadInsert.join();
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }
    }

    static void propagationRequiredNew(EntityManager entityManager,
                                       TransactionTemplate transactionTemplate) {
        Thread threadInsert = Thread.startVirtualThread(() -> {
            transactionTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
            transactionTemplate.execute(status -> {
                entityManager.persist(new User("Luci", "Test"));
                entityManager.flush();
                sleep(2_000);
                transactionTemplate.execute(status2 -> {
                    entityManager.persist(new User("Mark", "Test"));
                    entityManager.flush();
                    return null;
                });
                sleep(2_000);
                return null;
            });
        });
        Thread.startVirtualThread(() -> {
            while (threadInsert.isAlive()) {
                countUsers(entityManager);
                sleep(100);
            }
        });

        try {
            threadInsert.join();
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }
    }

    static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }
    }

    @Bean
    public DataSource dataSource() {
        DriverManagerDataSource dataSource = new DriverManagerDataSource();
        dataSource.setDriverClassName("org.postgresql.Driver");
        dataSource.setUrl("jdbc:postgresql://localhost:5432/mydatabase");
        dataSource.setUsername("admin");
        dataSource.setPassword("password");
        return dataSource;
    }

    @Bean
    public LocalContainerEntityManagerFactoryBean entityManagerFactory(DataSource dataSource) {
        LocalContainerEntityManagerFactoryBean em = new LocalContainerEntityManagerFactoryBean();
        em.setDataSource(dataSource);
        em.setPackagesToScan("org.example.jpa");

        JpaVendorAdapter vendorAdapter = new HibernateJpaVendorAdapter();
        em.setJpaVendorAdapter(vendorAdapter);
        Properties props = new Properties();
        props.setProperty("hibernate.show_sql", "true");
        props.setProperty("hibernate.format_sql", "true");
        props.setProperty("hibernate.hbm2ddl.auto", "update");
        em.setJpaProperties(props);

        return em;
    }

    @Bean
    public PlatformTransactionManager transactionManager(LocalContainerEntityManagerFactoryBean entityManagerFactory) {
        JpaTransactionManager transactionManager = new JpaTransactionManager();
        transactionManager.setEntityManagerFactory(entityManagerFactory.getObject());
        return transactionManager;
    }
}
