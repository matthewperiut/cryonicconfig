// Self-check for the config logic, no game needed:
//   java -ea -cp <built cryonicconfig jar>:<gson jar>:<minecraft jar> tool/ConfigCheck.java
import com.periut.cryonicconfig.*;
import java.nio.file.*;

public class ConfigCheck {
    public static void main(String[] args) throws Exception {
        Path game = Files.createTempDirectory("cryonic");
        Path config = Files.createDirectories(game.resolve("config"));
        Files.writeString(config.resolve("kept.json"), "{\"count\": 5, \"name\": \"é\"}");
        Files.writeString(config.resolve("typo.json"), "{\"count\": 5,, }");
        System.setProperty("user.dir", game.toString());

        // A file is loaded even with no cryonicconfig.json mapping, without calling init()
        ConfigStorage kept = CryonicConfig.getConfig("kept");
        assert kept.getInt("count", 1) == 5 : "existing value lost";
        assert kept.getString("name", "x").equals("é");

        // A typo does not crash, and the original text survives
        assert CryonicConfig.getConfig("typo").getInt("count", 1) == 1;
        assert Files.readString(config.resolve("typo.json.broken")).contains(",,");

        kept.setInt("other", 2);
        assert !Files.readString(config.resolve("kept.json")).contains("5.0") : "int rewritten as double";

        // Server values override only the keys that were synced, and are read as the requested type
        UtilityCryonicConfig.handleSyncMessage("kept", "count", "9");
        UtilityCryonicConfig.handleSyncMessage("kept", "label", "123");
        assert CryonicConfig.getConfig("kept").getInt("count", 1) == 9;
        assert CryonicConfig.getConfig("kept").getString("label", "x").equals("123");
        assert CryonicConfig.getConfig("kept").getInt("other", 1) == 2 : "unsynced key replaced by default";

        System.out.println("OK");
    }
}
