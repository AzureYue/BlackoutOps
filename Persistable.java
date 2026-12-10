package blackoutops;

/**
 * Interface representing domain objects that can be serialized to a
 * pipe-delimited text row for human-readable .txt persistence.
 */
public interface Persistable {

    /** Field delimiter used across all .txt persistence files. */
    public static final String SEP = "|";

    /**
     * Converts this object into a single pipe-delimited text row.
     *
     * Precondition: Object fields are initialized.
     * Postcondition: Returns a non-null pipe-delimited String without newlines.
     *
     * @return pipe-delimited representation of this object
     */
    public String toTxtRow();
}
