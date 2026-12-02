package com.gielinorgreeks;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import javax.inject.Inject;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.util.AsyncBufferedImage;
import net.runelite.http.api.item.ItemPrice;

/**
 * Sidebar panel for searching tradeable items and viewing current GE prices.
 */
class GielinorGreeksPanel extends PluginPanel
{
	private static final int MAX_RESULTS = 10;

	private final ItemManager itemManager;
	private final ClientThread clientThread;
	private final ScheduledExecutorService executor;

	private final JTextField searchField = new JTextField();
	private final JPanel resultsPanel = new JPanel();
	private final JLabel statusLabel = new JLabel(" ");
	private final JPanel detailPanel = new JPanel();
	private final JLabel detailIconLabel = new JLabel();
	private final JLabel detailNameLabel = new JLabel();
	private final JLabel detailPriceLabel = new JLabel();

	@Inject
	GielinorGreeksPanel(ItemManager itemManager, ClientThread clientThread, ScheduledExecutorService executor)
	{
		super(false);
		this.itemManager = itemManager;
		this.clientThread = clientThread;
		this.executor = executor;

		setBorder(new EmptyBorder(10, 10, 10, 10));
		setBackground(ColorScheme.DARK_GRAY_COLOR);
		setLayout(new BorderLayout(0, 8));

		searchField.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		searchField.setForeground(Color.WHITE);
		searchField.setCaretColor(Color.WHITE);
		searchField.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR),
			new EmptyBorder(5, 8, 5, 8)
		));
		searchField.addKeyListener(new KeyAdapter()
		{
			@Override
			public void keyPressed(KeyEvent e)
			{
				if (e.getKeyCode() == KeyEvent.VK_ENTER)
				{
					search();
				}
			}
		});

		statusLabel.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		statusLabel.setHorizontalAlignment(JLabel.CENTER);

		resultsPanel.setLayout(new GridLayout(0, 1, 0, 4));
		resultsPanel.setBackground(ColorScheme.DARK_GRAY_COLOR);

		JPanel resultsWrapper = new JPanel(new BorderLayout());
		resultsWrapper.setBackground(ColorScheme.DARK_GRAY_COLOR);
		resultsWrapper.add(resultsPanel, BorderLayout.NORTH);

		JScrollPane scrollPane = new JScrollPane(resultsWrapper);
		scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		scrollPane.setBackground(ColorScheme.DARK_GRAY_COLOR);
		scrollPane.getViewport().setBackground(ColorScheme.DARK_GRAY_COLOR);
		scrollPane.setBorder(null);

		detailPanel.setLayout(new BorderLayout(8, 4));
		detailPanel.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		detailPanel.setBorder(new EmptyBorder(10, 10, 10, 10));
		detailPanel.setVisible(false);

		detailNameLabel.setForeground(Color.WHITE);
		detailNameLabel.setFont(detailNameLabel.getFont().deriveFont(Font.BOLD));
		detailPriceLabel.setForeground(ColorScheme.GRAND_EXCHANGE_PRICE);

		JPanel detailText = new JPanel(new GridLayout(0, 1, 0, 2));
		detailText.setOpaque(false);
		detailText.add(detailNameLabel);
		detailText.add(detailPriceLabel);

		detailPanel.add(detailIconLabel, BorderLayout.WEST);
		detailPanel.add(detailText, BorderLayout.CENTER);

		JPanel north = new JPanel(new BorderLayout(0, 6));
		north.setOpaque(false);
		north.add(searchField, BorderLayout.NORTH);
		north.add(statusLabel, BorderLayout.SOUTH);

		add(north, BorderLayout.NORTH);
		add(scrollPane, BorderLayout.CENTER);
		add(detailPanel, BorderLayout.SOUTH);
	}

	private void search()
	{
		final String query = searchField.getText();
		if (query == null || query.trim().isEmpty())
		{
			return;
		}

		final String trimmed = query.trim();
		statusLabel.setText("Searching...");
		resultsPanel.removeAll();
		resultsPanel.revalidate();
		resultsPanel.repaint();
		hideDetail();

		// Keep the EDT free; ItemManager.search uses a local cache.
		executor.execute(() ->
		{
			final List<ItemPrice> matches = itemManager.search(trimmed);
			SwingUtilities.invokeLater(() -> showResults(matches));
		});
	}

	private void showResults(List<ItemPrice> matches)
	{
		resultsPanel.removeAll();

		if (matches.isEmpty())
		{
			statusLabel.setText("No items found");
			resultsPanel.revalidate();
			resultsPanel.repaint();
			return;
		}

		statusLabel.setText(" ");
		final int limit = Math.min(MAX_RESULTS, matches.size());
		for (int i = 0; i < limit; i++)
		{
			resultsPanel.add(createResultRow(matches.get(i)));
		}

		resultsPanel.revalidate();
		resultsPanel.repaint();
	}

	private JPanel createResultRow(ItemPrice item)
	{
		JPanel row = new JPanel(new BorderLayout(8, 0));
		row.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		row.setBorder(new EmptyBorder(4, 6, 4, 6));
		row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

		JLabel iconLabel = new JLabel();
		iconLabel.setPreferredSize(new Dimension(32, 32));
		AsyncBufferedImage image = itemManager.getImage(item.getId());
		image.addTo(iconLabel);

		JLabel nameLabel = new JLabel(item.getName());
		nameLabel.setForeground(Color.WHITE);

		row.add(iconLabel, BorderLayout.WEST);
		row.add(nameLabel, BorderLayout.CENTER);

		row.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mouseClicked(MouseEvent e)
			{
				showDetail(item);
			}

			@Override
			public void mouseEntered(MouseEvent e)
			{
				row.setBackground(ColorScheme.DARK_GRAY_HOVER_COLOR);
			}

			@Override
			public void mouseExited(MouseEvent e)
			{
				row.setBackground(ColorScheme.DARKER_GRAY_COLOR);
			}
		});

		return row;
	}

	private void showDetail(ItemPrice item)
	{
		// Image loading / client lookups stay on the client thread when required.
		clientThread.invokeLater(() ->
		{
			final AsyncBufferedImage image = itemManager.getImage(item.getId());
			final String name = item.getName();
			final long price = item.getPrice();

			SwingUtilities.invokeLater(() ->
			{
				detailIconLabel.setIcon(null);
				image.addTo(detailIconLabel);
				detailNameLabel.setText(name);

				if (price <= 0)
				{
					detailPriceLabel.setText("Price unavailable");
				}
				else
				{
					detailPriceLabel.setText(String.format("%,d gp", price));
				}

				detailPanel.setVisible(true);
				detailPanel.revalidate();
				detailPanel.repaint();
			});
		});
	}

	private void hideDetail()
	{
		detailPanel.setVisible(false);
		detailIconLabel.setIcon(null);
		detailNameLabel.setText("");
		detailPriceLabel.setText("");
	}
}
