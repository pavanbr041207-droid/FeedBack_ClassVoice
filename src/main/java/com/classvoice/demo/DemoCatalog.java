package com.classvoice.demo;

import java.util.List;
import java.util.Optional;

/** The fixed subjects and classes a demo visitor can pick. Nothing here comes from the real college data. */
public final class DemoCatalog {

    public record Option(String id, String name) {

        public String getId() {
            return id;
        }

        public String getName() {
            return name;
        }
    }

    public static final List<Option> SUBJECTS = List.of(
            new Option("ds", "Data Structures"),
            new Option("dbms", "Database Systems"),
            new Option("os", "Operating Systems"),
            new Option("cn", "Computer Networks"),
            new Option("maths", "Engineering Mathematics"));

    public static final List<Option> SECTIONS = List.of(
            new Option("cse-a", "CSE - Section A"),
            new Option("cse-b", "CSE - Section B"),
            new Option("ece-a", "ECE - Section A"));

    private DemoCatalog() {
    }

    public static Optional<Option> subject(String id) {
        return find(SUBJECTS, id);
    }

    public static Optional<Option> section(String id) {
        return find(SECTIONS, id);
    }

    private static Optional<Option> find(List<Option> list, String id) {
        if (id == null) {
            return Optional.empty();
        }
        String wanted = id.trim();
        return list.stream().filter(o -> o.id().equals(wanted)).findFirst();
    }
}
