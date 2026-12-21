package org.spongycastle.util;

/**
 * An interface defining a list of strings.
 */
public interface StringList
        extends Iterable<String> {
    /**
     * Add a String to the list.
     *
     * @param s the String to add.
     * @return true
     */
    boolean add(String s);

    /**
     * Get the string at index index.
     *
     * @param index the index position of the String of interest.
     * @return the String at position index.
     */
    String get(int index);

    int size();

}
