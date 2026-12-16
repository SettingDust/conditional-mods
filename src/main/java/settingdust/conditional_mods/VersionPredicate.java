package settingdust.conditional_mods;

import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/** Space-separated Fabric version constraints, all of which must match. */
final class VersionPredicate implements Predicate<String> {
    private static final Pattern TERM = Pattern.compile("(>=|<=|>|<|=|~|\\^)?(.*)");
    private static final Pattern WILDCARD = Pattern.compile("([0-9]+(?:[.][0-9]+)*)(?:[.][xX*])+(?:[+].*)?");
    private final List<Predicate<Version>> terms;

    private VersionPredicate(String expression) {
        terms = Arrays.stream(expression.strip().split("\\s+"))
                .filter(term -> !term.equals("*"))
                .map(VersionPredicate::parseTerm)
                .toList();
    }

    static VersionPredicate parse(String expression) {
        return new VersionPredicate(expression);
    }

    @Override
    public boolean test(String installed) {
        var version = Version.parse(installed);
        return terms.stream().allMatch(term -> term.test(version));
    }

    private static Predicate<Version> parseTerm(String term) {
        var matcher = TERM.matcher(term);
        if (!matcher.matches() || matcher.group(2).isEmpty())
            throw new IllegalArgumentException("Missing version in " + term);
        var operator = matcher.group(1) == null ? "=" : matcher.group(1);
        var value = matcher.group(2);
        var wildcard = WILDCARD.matcher(value);
        if (wildcard.matches()) {
            if (!operator.equals("=")) throw new IllegalArgumentException("Unexpected wildcard in " + term);
            var prefix = Version.parse(wildcard.group(1));
            if (prefix.components == null) return actual -> actual.text.equals(value);
            return actual -> actual.matchesPrefix(prefix, prefix.components.length);
        }

        var bound = Version.parse(value);
        if (bound.components == null) {
            if (operator.equals("<") || operator.equals(">"))
                throw new IllegalArgumentException("Expected semantic version in " + term);
            return actual -> actual.text.equals(value);
        }

        return actual -> {
            if (actual.components == null) return false;
            int order = actual.compare(bound);
            return switch (operator) {
                case ">=" -> order >= 0;
                case "<=" -> order <= 0;
                case ">" -> order > 0;
                case "<" -> order < 0;
                case "^" -> order >= 0 && actual.matchesPrefix(bound, 1);
                case "~" -> order >= 0 && actual.matchesPrefix(bound, 2);
                default -> order == 0;
            };
        };
    }

    private record Version(String text, int[] components, String[] prerelease) {
        private static final Pattern SEMANTIC = Pattern.compile(
                "([0-9]+(?:[.][0-9]+)*)(?:-((?:[-0-9A-Za-z]+(?:[.][-0-9A-Za-z]+)*)?))?(?:[+].*)?");
        private static final Pattern NUMBER = Pattern.compile("0|[1-9][0-9]*");

        static Version parse(String text) {
            if (text.isEmpty()) throw new IllegalArgumentException("Empty version");
            var matcher = SEMANTIC.matcher(text);
            if (matcher.matches()) {
                try {
                    var components = Arrays.stream(matcher.group(1).split("[.]"))
                            .mapToInt(Integer::parseInt).toArray();
                    var pre = matcher.group(2);
                    if (pre == null) return new Version(text, components, null);
                    return new Version(text, components, pre.isEmpty() ? new String[0] : pre.split("[.]"));
                } catch (NumberFormatException ignored) {
                    // Fabric treats components outside the int range as non-semantic.
                }
            }
            return new Version(text, null, null);
        }

        private int component(int index) {
            return index < components.length ? components[index] : 0;
        }

        boolean matchesPrefix(Version other, int length) {
            if (components == null) return false;
            for (int i = 0; i < length; i++) {
                if (component(i) != other.component(i)) return false;
            }
            return true;
        }

        int compare(Version other) {
            for (int i = 0; i < Math.max(components.length, other.components.length); i++) {
                int order = Integer.compare(component(i), other.component(i));
                if (order != 0) return order;
            }
            if (prerelease == null) return other.prerelease == null ? 0 : 1;
            if (other.prerelease == null) return -1;
            for (int i = 0; i < Math.min(prerelease.length, other.prerelease.length); i++) {
                int order = compareIdentifier(prerelease[i], other.prerelease[i]);
                if (order != 0) return order;
            }
            return Integer.compare(prerelease.length, other.prerelease.length);
        }

        private static int compareIdentifier(String a, String b) {
            boolean numericA = NUMBER.matcher(a).matches();
            boolean numericB = NUMBER.matcher(b).matches();
            if (numericA != numericB) return numericA ? -1 : 1;
            if (numericA && a.length() != b.length()) return Integer.compare(a.length(), b.length());
            return a.compareTo(b);
        }
    }
}
