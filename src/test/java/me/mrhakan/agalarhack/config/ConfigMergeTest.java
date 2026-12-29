package me.mrhakan.agalarhack.config;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ConfigMergeTest {
    private static JsonObject modules(String json) { return JsonParser.parseString(json.replace('\'', '"')).getAsJsonObject(); }

    private static final String START = "{'Aura':{'settings':{'enabled':false,'range':4.0}},'ESP':{'settings':{'enabled':true}}}";

    @Test void anAddOnThatIsNotThereTodayKeepsItsSettings() {
        var file = modules("{'Aura':{'settings':{'range':3.0}},'AddOnModule':{'settings':{'secret':7.0}}}");
        ConfigMerge.lay(file, null, modules(START));
        assertEquals(modules("{'Aura':{'settings':{'range':4.0,'enabled':false}},'AddOnModule':{'settings':{'secret':7.0}},'ESP':{'settings':{'enabled':true}}}"), file);
    }

    @Test void whatAnotherGameHasChangedStaysUnlessItIsChangedHereToo() {
        // The other one has switched ESP off and has set the range to 5. Here only Aura is switched on.
        var file = modules("{'Aura':{'settings':{'enabled':false,'range':5.0}},'ESP':{'settings':{'enabled':false}}}");
        ConfigMerge.lay(file, modules(START), modules("{'Aura':{'settings':{'enabled':true,'range':4.0}},'ESP':{'settings':{'enabled':true}}}"));
        assertEquals(modules("{'Aura':{'settings':{'enabled':true,'range':5.0}},'ESP':{'settings':{'enabled':false}}}"), file);
    }

    @Test void theSecondChangeHereDoesNotBringTheFirstStateBack() {
        var file = modules(START);
        var first = modules("{'Aura':{'settings':{'enabled':true,'range':4.0}},'ESP':{'settings':{'enabled':true}}}");
        ConfigMerge.lay(file, modules(START), first);
        // Now the other game writes, and then this one switches ESP off.
        file.getAsJsonObject("Aura").getAsJsonObject("settings").addProperty("range", 6.0);
        ConfigMerge.lay(file, first, modules("{'Aura':{'settings':{'enabled':true,'range':4.0}},'ESP':{'settings':{'enabled':false}}}"));
        assertEquals(modules("{'Aura':{'settings':{'enabled':true,'range':6.0}},'ESP':{'settings':{'enabled':false}}}"), file);
    }

    @Test void aSettingThatIsGoneGoesFromTheFile() {
        var file = modules("{'Aura':{'settings':{'old':1.0,'range':4.0}}}");
        ConfigMerge.lay(file, modules("{'Aura':{'settings':{'old':1.0,'range':4.0}}}"), modules("{'Aura':{'settings':{'range':4.0}}}"));
        assertEquals(modules("{'Aura':{'settings':{'range':4.0}}}"), file);
    }
}
