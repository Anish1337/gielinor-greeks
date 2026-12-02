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
 * Sidebar panel for searching tradeable items and viewing GE price / volatility.
 */
class GielinorGreeksPanel extends PluginPanel
{
	private static final int MAX_RESULTS = 10;

	private final ItemManager itemManager;
	private final ClientThread clientThread;
	private final ScheduledExecutorService executor;
	private final PriceHistoryClient priceHistoryClient;

	private final JTextField searchField = new JTextField();
	private final JPanel resultsPanel = new JPanel();
	private final JLabel statusLabel = new JLabel(" ");
	private final JPanel detailPanel = new JPanel();
	private final JLabel detailIconLabel = new JLabel();
	private final JLabel detailNameLabel = new JLabel();
	private final JLabel detailPriceLabel = new JLabel();
	private final JLabel detailVol30Label = new JLabel();
	private final JLabel detailVol1yLabel = new JLabel();

	private int historyRequestId;

	@Inject
	GielinorGreeksPanel(
		ItemManager itemManager,
		ClientThread clientThread,
		ScheduledExecutorService executor,
		PriceHistoryClient priceHistoryClient)
	{
		super(false);
		this.itemManager = itemManager;
		this.clientThread = clientThread;
		this.executor = executor;
		this.priceHistoryClient = priceHistoryClient;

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
		detailVol30Label.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		detailVol1yLabel.setForeground(ColorScheme.LIGHT_GRAY_COLOR);

		JPanel detailText = new JPanel(new GridLayout(0, 1, 0, 2));
		detailText.setOpaque(false);
		detailText.add(detailNameLabel);
		detailText.add(detailPriceLabel);
		detailText.add(detailVol30Label);
		detailText.add(detailVol1yLabel);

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

		executor.execute(() ->
		{
			try
			{
				final List<ItemPrice> matches = itemManager.search(trimmed);
				SwingUtilities.invokeLater(() -> showResults(matches));
			}
			catch (Exception e)
			{
				SwingUtilities.invokeLater(() ->
				{
					statusLabel.setText("Search failed");
					resultsPanel.removeAll();
					resultsPanel.revalidate();
					resultsPanel.repaint();
				});
			}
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
		clientThread.invokeLater(() ->
		{
			final AsyncBufferedImage image = itemManager.getImage(item.getId());
			final String name = item.getName();
			final long price = item.getPrice();
			final int itemId = item.getId();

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

				detailVol30Label.setText("Loading…");
				detailVol1yLabel.setText(" ");
				detailPanel.setVisible(true);
				detailPanel.revalidate();
				detailPanel.repaint();

				fetchVolatility(itemId);
			});
		});
	}

	private void fetchVolatility(int itemId)
	{
		final int requestId = ++historyRequestId;

		priceHistoryClient.fetchAsync(itemId, series ->
			SwingUtilities.invokeLater(() ->
			{
				if (requestId != historyRequestId)
				{
					return;
				}

				if (series == null || series.size() < 2)
				{
					detailVol30Label.setText("History unavailable");
					detailVol1yLabel.setText(" ");
					return;
				}

				double vol30 = Volatility.annualized(Volatility.lastDays(series, 30));
				double vol1y = Volatility.annualized(series);

				detailVol30Label.setText("Volatility (30d): " + formatVol(vol30));
				detailVol1yLabel.setText("(1y): " + formatVol(vol1y));
			}));
	}

	private static String formatVol(double vol)
	{
		if (Double.isNaN(vol) || Double.isInfinite(vol))
		{
			return "n/a";
		}
		return String.format("%.1f%%", vol * 100.0);
	}

	private void hideDetail()
	{
		historyRequestId++;
		priceHistoryClient.cancelInFlight();
		detailPanel.setVisible(false);
		detailIconLabel.setIcon(null);
		detailNameLabel.setText("");
		detailPriceLabel.setText("");
		detailVol30Label.setText("");
		detailVol1yLabel.setText("");
	}

	void shutdown()
	{
		historyRequestId++;
		priceHistoryClient.cancelInFlight();
	}
}
