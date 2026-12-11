package edu.navigator.graph;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Immutable directed acyclic graph of one course's knowledge points. An edge a -> b means a is a
 * prerequisite of b. Node order follows the course, so results are stable and readable.
 */
public final class KnowledgeGraph {
    private final List<String> nodes;
    private final Map<String, Set<String>> next = new LinkedHashMap<>();
    private final Map<String, Set<String>> previous = new LinkedHashMap<>();

    public KnowledgeGraph(List<String> pointIds, List<Prerequisite> links) {
        this.nodes = List.copyOf(pointIds);
        for (String id : nodes) {
            next.put(id, new LinkedHashSet<>());
            previous.put(id, new LinkedHashSet<>());
        }
        for (Prerequisite link : links) {
            if (!next.containsKey(link.fromPointId()) || !next.containsKey(link.toPointId())) continue;
            next.get(link.fromPointId()).add(link.toPointId());
            previous.get(link.toPointId()).add(link.fromPointId());
        }
    }

    public List<String> nodes() { return nodes; }
    public Set<String> directPrerequisites(String pointId) { return Collections.unmodifiableSet(previous.getOrDefault(pointId, Set.of())); }
    public Set<String> unlocks(String pointId) { return Collections.unmodifiableSet(next.getOrDefault(pointId, Set.of())); }
    public int edgeCount() { return next.values().stream().mapToInt(Set::size).sum(); }

    /** True when adding from -> to would close a cycle, i.e. "to" already leads to "from". */
    public boolean wouldCreateCycle(String from, String to) {
        return from.equals(to) || reachable(to).contains(from);
    }

    /** Kahn's algorithm; ties are broken by the course order of the points. */
    public List<String> topologicalOrder() {
        Map<String, Integer> indegree = new HashMap<>();
        for (String id : nodes) indegree.put(id, previous.get(id).size());
        List<String> order = new ArrayList<>();
        List<String> ready = new ArrayList<>(nodes.stream().filter(id -> indegree.get(id) == 0).toList());
        while (!ready.isEmpty()) {
            ready.sort((a, b) -> Integer.compare(nodes.indexOf(a), nodes.indexOf(b)));
            String id = ready.remove(0);
            order.add(id);
            for (String child : next.get(id)) {
                if (indegree.merge(child, -1, Integer::sum) == 0) ready.add(child);
            }
        }
        return order;
    }

    /** Every point that must be learned before this one, nearest first. */
    public Set<String> prerequisitesOf(String pointId) {
        Set<String> result = new LinkedHashSet<>();
        Deque<String> queue = new ArrayDeque<>(previous.getOrDefault(pointId, Set.of()));
        while (!queue.isEmpty()) {
            String id = queue.poll();
            if (result.add(id)) queue.addAll(previous.get(id));
        }
        return result;
    }

    /** Shortest chain of prerequisites from one point to another (BFS), or empty when there is none. */
    public List<String> path(String from, String to) {
        if (!next.containsKey(from) || !next.containsKey(to)) return List.of();
        Map<String, String> parent = new HashMap<>();
        Deque<String> queue = new ArrayDeque<>(List.of(from));
        Set<String> seen = new LinkedHashSet<>(List.of(from));
        while (!queue.isEmpty()) {
            String id = queue.poll();
            if (id.equals(to)) {
                List<String> path = new ArrayList<>();
                for (String step = to; step != null; step = parent.get(step)) path.add(0, step);
                return path;
            }
            for (String child : next.get(id)) if (seen.add(child)) { parent.put(child, id); queue.add(child); }
        }
        return List.of();
    }

    private Set<String> reachable(String start) {
        Set<String> seen = new LinkedHashSet<>();
        Deque<String> queue = new ArrayDeque<>(List.of(start));
        while (!queue.isEmpty()) {
            String id = queue.poll();
            if (seen.add(id)) queue.addAll(next.getOrDefault(id, Set.of()));
        }
        return seen;
    }
}
