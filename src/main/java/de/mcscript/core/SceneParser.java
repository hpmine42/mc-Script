package de.mcscript.core;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Strict whitelist parser, with bounded input and explicit duplicate-key detection. */
public final class SceneParser {
    public static final int MAX_BYTES = 262144, MAX_ACTIONS = 512, MAX_TICKS = 12000;
    private SceneParser() {}
    public static Scene read(Path path) throws IOException {
        byte[] bytes;
        try (InputStream in = Files.newInputStream(path)) { bytes = in.readNBytes(MAX_BYTES + 1); }
        if (bytes.length > MAX_BYTES) throw new IllegalArgumentException("file exceeds 256 KiB");
        String text;
        try { text = StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString(); }
        catch (java.nio.charset.CharacterCodingException e) { throw new IllegalArgumentException("invalid UTF-8", e); }
        try (JsonReader r = new JsonReader(new StringReader(text))) {
            r.setLenient(false);
            Object raw = value(r, 0);
            if (r.peek() != JsonToken.END_DOCUMENT) throw new IllegalArgumentException("trailing data");
            return parse(raw);
        } catch (IOException | IllegalStateException | NumberFormatException e) { throw new IllegalArgumentException("invalid JSON: " + e.getMessage(), e); }
    }
    private static Object value(JsonReader r, int depth) throws IOException {
        if (depth > 8) throw new IllegalArgumentException("JSON nesting exceeds 8");
        return switch (r.peek()) {
            case BEGIN_OBJECT -> { Map<String,Object> m = new LinkedHashMap<>(); r.beginObject(); while (r.hasNext()) { String k = r.nextName(); if (m.containsKey(k)) throw new IllegalArgumentException("duplicate key: " + k); m.put(k, value(r, depth+1)); } r.endObject(); yield m; }
            case BEGIN_ARRAY -> { List<Object> a = new ArrayList<>(); r.beginArray(); while (r.hasNext()) { if (a.size() >= MAX_ACTIONS) throw new IllegalArgumentException("array too large"); a.add(value(r, depth+1)); } r.endArray(); yield a; }
            case STRING -> r.nextString();
            case NUMBER -> new BigDecimal(r.nextString());
            case BOOLEAN -> r.nextBoolean();
            case NULL -> { r.nextNull(); yield null; }
            default -> throw new IllegalArgumentException("unexpected JSON token");
        };
    }
    public static Scene parse(Object raw) {
        Map<String,Object> root = object(raw, "scene"); keys(root, "scene", "version", "name", "stop_on_error", "steps");
        if (integer(root, "version", 1, 1) != 1) throw new IllegalArgumentException("unsupported version");
        String name = string(root, "name"); if (name.isBlank() || name.length() > 80) throw new IllegalArgumentException("name must be 1–80 characters");
        boolean stop = true; if (root.containsKey("stop_on_error")) { if (!(root.get("stop_on_error") instanceof Boolean b)) throw new IllegalArgumentException("stop_on_error must be boolean"); stop = b; }
        List<Object> steps = array(root.get("steps"), "steps"); if (steps.isEmpty()) throw new IllegalArgumentException("steps must not be empty");
        List<List<Scene.Action>> result = new ArrayList<>(); int count = 0, total = 0;
        for (Object item : steps) {
            List<Object> group = item instanceof List<?> ? array(item, "parallel group") : Collections.singletonList(item);
            if (group.isEmpty() || group.size() > 16) throw new IllegalArgumentException("parallel group must contain 1–16 actions");
            List<Scene.Action> actions = new ArrayList<>(); Set<Scene.Resource> used = EnumSet.noneOf(Scene.Resource.class); int duration = 0;
            for (Object o : group) { Scene.Action a = action(object(o, "action")); if (++count > MAX_ACTIONS) throw new IllegalArgumentException("too many actions"); for (Scene.Resource res : a.resources()) if (!used.add(res)) throw new IllegalArgumentException("parallel resource conflict: " + res); actions.add(a); duration = Math.max(duration, a.ticks()); }
            total += duration; if (total > MAX_TICKS) throw new IllegalArgumentException("scene exceeds 12000 ticks"); result.add(actions);
        }
        return new Scene(name, stop, result);
    }
    // Fixed registry: scenes select only built-in validators, never code or class names.
    private static final Map<String, java.util.function.Function<Map<String,Object>, Scene.Action>> ACTIONS = Map.of(
        "wait", m -> { keys(m,"wait","type","ticks"); return new Scene.Action("wait",integer(m,"ticks",1,1200),"",0,0,Set.of()); },
        "move", m -> { keys(m,"move","type","ticks","direction"); String d=string(m,"direction"); if (!Set.of("forward","back","left","right","jump","sneak","sprint_forward").contains(d)) throw new IllegalArgumentException("unknown movement direction: " + d); return new Scene.Action("move",integer(m,"ticks",1,1200),d,0,0,Set.of(Scene.Resource.MOVEMENT)); },
        "look", m -> look(m,"look"),
        "look_relative", m -> look(m,"look_relative"),
        "caption", m -> { keys(m,"caption","type","ticks","text"); String text=string(m,"text"); if (text.isBlank() || text.length()>160 || text.codePoints().anyMatch(Character::isISOControl)) throw new IllegalArgumentException("caption text must be 1–160 printable characters"); return new Scene.Action("caption",integer(m,"ticks",1,1200),text,0,0,Set.of(Scene.Resource.OVERLAY)); },
        "hotbar", m -> { keys(m,"hotbar","type","slot"); return new Scene.Action("hotbar",1,"",integer(m,"slot",1,9),0,Set.of(Scene.Resource.INVENTORY,Scene.Resource.MAIN_HAND)); },
        "use_block", m -> interaction(m,"use_block"),
        "place_block", m -> interaction(m,"place_block"),
        "use_entity", m -> interaction(m,"use_entity"),
        "mine_block", m -> { keys(m,"mine_block","type","ticks"); return new Scene.Action("mine_block",integer(m,"ticks",1,1200),"",0,0,Set.of(Scene.Resource.MOVEMENT,Scene.Resource.CAMERA,Scene.Resource.INVENTORY,Scene.Resource.MAIN_HAND)); }
    );
    private static Scene.Action interaction(Map<String,Object> m, String type) {
        keys(m,type,"type","hand"); String hand=string(m,"hand");
        if (!Set.of("main","off").contains(hand)) throw new IllegalArgumentException("hand must be main or off");
        return new Scene.Action(type,1,hand,0,0,Set.of(Scene.Resource.MOVEMENT,Scene.Resource.CAMERA,Scene.Resource.INVENTORY,hand.equals("main") ? Scene.Resource.MAIN_HAND : Scene.Resource.OFF_HAND));
    }
    private static Scene.Action look(Map<String,Object> m, String type) {
        keys(m,type,"type","ticks","yaw","pitch");
        return new Scene.Action(type,integer(m,"ticks",1,1200),"",number(m,"yaw",-360,360),number(m,"pitch",-90,90),Set.of(Scene.Resource.CAMERA));
    }
    private static Scene.Action action(Map<String,Object> m) {
        String type=string(m,"type"); var parser=ACTIONS.get(type);
        if (parser==null) throw new IllegalArgumentException("unknown action: " + type);
        return parser.apply(m);
    }
    @SuppressWarnings("unchecked") private static Map<String,Object> object(Object o,String at) { if (!(o instanceof Map<?,?>)) throw new IllegalArgumentException(at + " must be object"); return (Map<String,Object>)o; }
    @SuppressWarnings("unchecked") private static List<Object> array(Object o,String at) { if (!(o instanceof List<?>)) throw new IllegalArgumentException(at + " must be array"); return (List<Object>)o; }
    private static void keys(Map<String,Object> m,String at,String... allowed) { Set<String> set=Set.of(allowed); for (String k:m.keySet()) if (!set.contains(k)) throw new IllegalArgumentException(at + ": unknown field " + k); }
    private static String string(Map<String,Object> m,String key) { if (!(m.get(key) instanceof String s)) throw new IllegalArgumentException(key + " must be string"); return s; }
    private static int integer(Map<String,Object> m,String key,int min,int max) { if (!(m.get(key) instanceof BigDecimal n)) throw new IllegalArgumentException(key + " must be an integer"); try { int i=n.intValueExact(); if (i < min || i > max) throw new IllegalArgumentException(key + " out of range " + min + ".." + max); return i; } catch (ArithmeticException e) { throw new IllegalArgumentException(key + " must be an integer in range"); } }
    private static float number(Map<String,Object> m,String key,int min,int max) { if (!(m.get(key) instanceof BigDecimal n) || n.compareTo(BigDecimal.valueOf(min)) < 0 || n.compareTo(BigDecimal.valueOf(max)) > 0) throw new IllegalArgumentException(key + " out of range " + min + ".." + max); return n.floatValue(); }
}
