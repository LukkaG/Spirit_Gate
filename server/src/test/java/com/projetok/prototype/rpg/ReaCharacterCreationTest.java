package com.projetok.prototype.rpg;

import com.projetok.multiplayer.NetworkPlayerVisuals;
import java.nio.file.Path;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Exercita o formulário real com os recursos novos, sem abrir janelas ou acessar saves. */
class ReaCharacterCreationTest {
    @Test void reaperOffersReaOptionsAndSpiritClearsAndDisablesThem() throws Exception {
        var project=Path.of("..");var visuals=NetworkPlayerVisuals.forSession(project,null);
        var catalog=CosmeticCatalog.session(project,false);
        SwingUtilities.invokeAndWait(()->{
            var form=new SessionCharacterCreation(visuals,catalog,null);form.setPlayerName("Teste REA");
            for(String race:new String[]{"human","reaper","aetheri"}) {
                form.setSelectedRace(race);assertTrue(form.hair.isEnabled());assertTrue(form.clothing.isEnabled());
                assertEquals(89,form.hair.getItemCount());assertEquals(84,form.clothing.getItemCount());
                form.hair.setSelectedItem(catalog.all("hair").stream().filter(v->v.id().equals("rea_h013")).findFirst().orElseThrow());
                form.clothing.setSelectedItem(catalog.all("clothing").stream().filter(v->v.id().equals("rea_c001")).findFirst().orElseThrow());
                assertEquals(new CosmeticCatalog.Selection("rea_h013","rea_c001"),form.selection().cosmetics());
            }
            form.setSelectedRace("spirit");assertFalse(form.hair.isEnabled());assertFalse(form.clothing.isEnabled());
            assertEquals(CosmeticCatalog.Selection.none(),form.selection().cosmetics());
        });
    }
}
