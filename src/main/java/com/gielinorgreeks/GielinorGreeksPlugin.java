package com.gielinorgreeks;

import java.awt.image.BufferedImage;
import javax.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.util.ImageUtil;

@Slf4j
@PluginDescriptor(
	name = "Gielinor Greeks",
	description = "Volatility and options analytics for Grand Exchange items",
	tags = {"grand exchange", "ge", "prices", "volatility", "options"}
)
public class GielinorGreeksPlugin extends Plugin
{
	@Inject
	private ClientToolbar clientToolbar;

	@Inject
	private GielinorGreeksPanel panel;

	private NavigationButton navigationButton;

	@Override
	protected void startUp()
	{
		final BufferedImage icon = ImageUtil.loadImageResource(getClass(), "icon_transparent.png");

		navigationButton = NavigationButton.builder()
			.tooltip("Gielinor Greeks")
			.icon(icon)
			.priority(5)
			.panel(panel)
			.build();

		clientToolbar.addNavigation(navigationButton);
		log.debug("Gielinor Greeks started");
	}

	@Override
	protected void shutDown()
	{
		panel.shutdown();
		clientToolbar.removeNavigation(navigationButton);
		log.debug("Gielinor Greeks stopped");
	}
}
