package vn.nextech.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class JpaEntityMappingTest {
    private static final List<Class<?>> ENTITIES = List.of(
        CategoryEntity.class,
        ProductEntity.class,
        CustomerAccountEntity.class,
        CustomerAddressEntity.class,
        LoyaltyWalletEntity.class,
        ProductReviewEntity.class
    );

    @Test
    void declaresAtLeastSixJpaEntitiesWithTablesAndIdentifiers() {
        assertTrue(ENTITIES.size() >= 6);
        for (Class<?> entity : ENTITIES) {
            assertNotNull(entity.getAnnotation(Entity.class), entity.getSimpleName());
            assertNotNull(entity.getAnnotation(Table.class), entity.getSimpleName());
            assertTrue(hasIdField(entity), entity.getSimpleName() + " must declare an @Id field");
        }
    }

    @Test
    void declaresRequiredRelationshipTypes() throws Exception {
        assertFieldAnnotation(ProductEntity.class, "category", ManyToOne.class);
        assertFieldAnnotation(CategoryEntity.class, "products", OneToMany.class);
        assertFieldAnnotation(CustomerAddressEntity.class, "account", ManyToOne.class);
        assertFieldAnnotation(CustomerAccountEntity.class, "addresses", OneToMany.class);
        assertFieldAnnotation(CustomerAccountEntity.class, "loyaltyWallet", OneToOne.class);
        assertFieldAnnotation(CustomerAccountEntity.class, "wishlistProducts", ManyToMany.class);
    }

    private static boolean hasIdField(Class<?> type) {
        for (Field field : type.getDeclaredFields()) {
            if (field.isAnnotationPresent(Id.class)) return true;
        }
        return false;
    }

    private static void assertFieldAnnotation(Class<?> owner, String name,
                                              Class<? extends java.lang.annotation.Annotation> annotation)
            throws Exception {
        Field field = owner.getDeclaredField(name);
        assertTrue(field.isAnnotationPresent(annotation),
            owner.getSimpleName() + "." + name + " must use " + annotation.getSimpleName());
    }
}
