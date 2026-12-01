import java.util.Locale;

/** Reusable category object, identified by its display name. */
public final class Category {
    private final int id;
    private final String name;

    public Category(int id, String name) {
        if (id <= 0 || name == null || name.isBlank())
            throw new IllegalArgumentException("Valid category ID and name required");
        this.id = id;
        this.name = name.trim();
    }

    public int getId() { return id; }
    public String getName() { return name; }

    @Override
    public boolean equals(Object other) {
        return other instanceof Category category && name.equalsIgnoreCase(category.name);
    }

    @Override
    public int hashCode() { return name.toLowerCase(Locale.ROOT).hashCode(); }

    @Override
    public String toString() { return name; }
}
