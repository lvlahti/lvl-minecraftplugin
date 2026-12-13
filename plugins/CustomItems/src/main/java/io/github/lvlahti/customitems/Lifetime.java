package io.github.lvlahti.customitems;
import com.google.gson.JsonObject;
import static io.github.lvlahti.customitems.Design.*;

final class Lifetime {
    static void initialize(JsonObject spec,long now) {
        switch (text(spec,"lifetime")) {
            case "wall" -> spec.addProperty("ends",now+60000L*number(spec,"minutes",1,525600));
            case "held","inventory","equipped" -> spec.addProperty("remaining",60000L*number(spec,"minutes",1,525600));
            case "date" -> {
                long time=spec.get("expiry").getAsLong();
                if (time<=now || time-now>315576000000L) throw new IllegalArgumentException("expiry");
                spec.addProperty("ends",time);
            }
            case "","unlimited" -> {}
            default -> throw new IllegalArgumentException("lifetime");
        }
    }

    static long remaining(JsonObject s,long now) {
        if (s.has("ends")) return s.get("ends").getAsLong()-now;
        return s.has("remaining") ? s.get("remaining").getAsLong() : Long.MAX_VALUE;
    }

    static boolean counts(JsonObject spec,boolean held,boolean equipped) {
        return switch (text(spec,"lifetime")) {
            case "inventory" -> true;
            case "held" -> held;
            case "equipped" -> equipped;
            default -> false;
        };
    }
}
