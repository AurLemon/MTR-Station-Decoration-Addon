package top.mcmtr.command;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import top.mcmtr.init.MSDNeoForge;

@EventBusSubscriber(modid = MSDNeoForge.MOD_ID)
public final class MSDProbeCommands {
	private MSDProbeCommands() {
	}

	@SubscribeEvent
	public static void register(RegisterCommandsEvent event) {
		if (FMLEnvironment.production || !Boolean.getBoolean("msd.enableProbes")) return;
		MSDProbeBlockEntityCommand.register(event);
		MSDProbeCatenaryCommand.register(event);
		MSDProbeCustomTextCommand.register(event);
		MSDProbeRigidCommand.register(event);
	}
}
