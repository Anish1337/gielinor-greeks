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
import javax.swing.Box;
import javax.swing.BoxLayout;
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
	private static final String VOL_TOOLTIP =
		"Typical yearly price swing, estimated from daily price changes.";
	private static final String MODEL_ESTIMATE_TOOLTIP = "Model estimate";
	private static final double DAYS_PER_YEAR = 365.0;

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
	private final JLabel detailRange7Caption = new JLabel();
	private final JLabel detailRange7Value = new JLabel();
	private final JLabel detailRange30Caption = new JLabel();
	private final JLabel detailRange30Value = new JLabel();
	private final JPanel targetPanel = new JPanel();
	private final JTextField targetField = new JTextField();
	private final JLabel targetProbLabel = new JLabel();

	private int historyRequestId;
	private double selectedSpot;
	private double selectedSigma30;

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
		resultsPanel.setAlignmentX(LEFT_ALIGNMENT);
		resultsPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));

		detailPanel.setLayout(new BorderLayout(8, 4));
		detailPanel.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		detailPanel.setBorder(new EmptyBorder(10, 10, 10, 10));
		detailPanel.setAlignmentX(LEFT_ALIGNMENT);
		detailPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
		detailPanel.setVisible(false);

		detailNameLabel.setForeground(Color.WHITE);
		detailNameLabel.setFont(detailNameLabel.getFont().deriveFont(Font.BOLD));
		detailPriceLabel.setForeground(ColorScheme.GRAND_EXCHANGE_PRICE);
		styleMuted(detailVol30Label);
		styleMuted(detailVol1yLabel);
		styleMuted(detailRange7Caption);
		styleMuted(detailRange7Value);
		styleMuted(detailRange30Caption);
		styleMuted(detailRange30Value);
		styleMuted(targetProbLabel);
		targetProbLabel.setToolTipText(MODEL_ESTIMATE_TOOLTIP);

		targetField.setBackground(ColorScheme.DARK_GRAY_COLOR);
		targetField.setForeground(Color.WHITE);
		targetField.setCaretColor(Color.WHITE);
		targetField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
		targetField.setAlignmentX(LEFT_ALIGNMENT);
		targetField.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR),
			new EmptyBorder(4, 6, 4, 6)
		));
		targetField.addKeyListener(new KeyAdapter()
		{
			@Override
			public void keyReleased(KeyEvent e)
			{
				updateTargetProbability();
			}
		});

		JLabel targetCaption = new JLabel("Target price (gp)");
		styleMuted(targetCaption);

		targetPanel.setOpaque(false);
		targetPanel.setAlignmentX(LEFT_ALIGNMENT);
		targetPanel.setLayout(new BoxLayout(targetPanel, BoxLayout.Y_AXIS));
		targetPanel.add(targetCaption);
		targetPanel.add(Box.createVerticalStrut(4));
		targetPanel.add(targetField);
		targetPanel.add(Box.createVerticalStrut(4));
		targetPanel.add(targetProbLabel);
		targetPanel.setVisible(false);

		JPanel header = new JPanel(new BorderLayout(8, 0));
		header.setOpaque(false);
		header.setAlignmentX(LEFT_ALIGNMENT);
		header.add(detailIconLabel, BorderLayout.WEST);
		header.add(detailNameLabel, BorderLayout.CENTER);

		JPanel detailText = new JPanel();
		detailText.setOpaque(false);
		detailText.setLayout(new BoxLayout(detailText, BoxLayout.Y_AXIS));
		detailText.add(header);
		detailText.add(Box.createVerticalStrut(2));
		detailText.add(detailPriceLabel);
		detailText.add(Box.createVerticalStrut(2));
		detailText.add(detailVol30Label);
		detailText.add(detailVol1yLabel);
		detailText.add(Box.createVerticalStrut(6));
		detailText.add(detailRange7Caption);
		detailText.add(detailRange7Value);
		detailText.add(Box.createVerticalStrut(4));
		detailText.add(detailRange30Caption);
		detailText.add(detailRange30Value);
		detailText.add(Box.createVerticalStrut(6));
		detailText.add(targetPanel);

		detailPanel.add(detailText, BorderLayout.CENTER);

		// Stack results then details at the top (no SOUTH gap on tall sidebars).
		JPanel stack = new JPanel();
		stack.setOpaque(false);
		stack.setLayout(new BoxLayout(stack, BoxLayout.Y_AXIS));
		stack.add(resultsPanel);
		stack.add(Box.createVerticalStrut(8));
		stack.add(detailPanel);

		JPanel stackTop = new JPanel(new BorderLayout());
		stackTop.setBackground(ColorScheme.DARK_GRAY_COLOR);
		stackTop.add(stack, BorderLayout.NORTH);

		JScrollPane scrollPane = new JScrollPane(stackTop);
		scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		scrollPane.setBackground(ColorScheme.DARK_GRAY_COLOR);
		scrollPane.getViewport().setBackground(ColorScheme.DARK_GRAY_COLOR);
		scrollPane.setBorder(null);

		JPanel north = new JPanel(new BorderLayout(0, 6));
		north.setOpaque(false);
		north.add(searchField, BorderLayout.NORTH);
		north.add(statusLabel, BorderLayout.SOUTH);

		add(north, BorderLayout.NORTH);
		add(scrollPane, BorderLayout.CENTER);
	}

	private static void styleMuted(JLabel label)
	{
		label.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		label.setAlignmentX(LEFT_ALIGNMENT);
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
				if (matches.isEmpty())
				{
					SwingUtilities.invokeLater(() ->
					{
						statusLabel.setText("No items found");
						resultsPanel.removeAll();
						resultsPanel.revalidate();
						resultsPanel.repaint();
					});
					return;
				}

				final int limit = Math.min(MAX_RESULTS, matches.size());
				final List<ItemPrice> limited = matches.subList(0, limit);

				// Resolve icons on the client thread, then paint on the EDT.
				clientThread.invokeLater(() ->
				{
					final AsyncBufferedImage[] images = new AsyncBufferedImage[limited.size()];
					for (int i = 0; i < limited.size(); i++)
					{
						images[i] = itemManager.getImage(limited.get(i).getId());
					}

					SwingUtilities.invokeLater(() -> showResults(limited, images));
				});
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

	private void showResults(List<ItemPrice> matches, AsyncBufferedImage[] images)
	{
		resultsPanel.removeAll();
		statusLabel.setText(" ");

		for (int i = 0; i < matches.size(); i++)
		{
			resultsPanel.add(createResultRow(matches.get(i), images[i]));
		}

		resultsPanel.revalidate();
		resultsPanel.repaint();
	}

	private JPanel createResultRow(ItemPrice item, AsyncBufferedImage image)
	{
		JPanel row = new JPanel(new BorderLayout(8, 0));
		row.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		row.setBorder(new EmptyBorder(4, 6, 4, 6));
		row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

		JLabel iconLabel = new JLabel();
		iconLabel.setPreferredSize(new Dimension(32, 32));
		if (image != null)
		{
			image.addTo(iconLabel);
		}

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
				selectedSpot = price;
				selectedSigma30 = Double.NaN;

				if (price <= 0)
				{
					detailPriceLabel.setText("Price unavailable");
				}
				else
				{
					detailPriceLabel.setText(String.format("%,d gp", price));
				}

				setWrappingText(detailVol30Label, "Loading…", null);
				setWrappingText(detailVol1yLabel, "", null);
				detailVol1yLabel.setVisible(false);
				clearRanges();
				detailPanel.setVisible(true);
				detailPanel.revalidate();
				detailPanel.repaint();

				fetchVolatility(itemId, price);
			});
		});
	}

	private void fetchVolatility(int itemId, long currentPrice)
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
					setWrappingText(detailVol30Label, "History unavailable", "History unavailable");
					detailVol1yLabel.setVisible(false);
					setWrappingText(detailVol1yLabel, "", null);
					clearRanges();
					return;
				}

				List<PricePoint> last30 = Volatility.lastDays(series, 30);
				VolatilityEstimate est30 = Volatility.estimate(last30, currentPrice);
				VolatilityEstimate est1y = Volatility.estimate(series, currentPrice);

				applyVolatilityLabels(est30, est1y);

				if (est30.isOk() && currentPrice > 0)
				{
					selectedSigma30 = est30.getValue();
					showRanges(currentPrice, est30.getValue());
				}
				else
				{
					selectedSigma30 = Double.NaN;
					clearRanges();
				}
			}));
	}

	private void applyVolatilityLabels(VolatilityEstimate est30, VolatilityEstimate est1y)
	{
		// Same reliability failure in both windows → one warning line only.
		if (!est30.isOk() && est30.getStatus() == est1y.getStatus())
		{
			String message = est30.getStatus().message();
			setWrappingText(detailVol30Label, message, message);
			detailVol1yLabel.setVisible(false);
			setWrappingText(detailVol1yLabel, "", null);
			return;
		}

		applyVolLabel(detailVol30Label, "Volatility (30d, annualized)", est30);
		detailVol1yLabel.setVisible(true);
		applyVolLabel(detailVol1yLabel, "Volatility (1y, annualized)", est1y);
	}

	private void applyVolLabel(JLabel label, String caption, VolatilityEstimate estimate)
	{
		if (!estimate.isOk())
		{
			String message = estimate.getStatus().message();
			setWrappingText(label, message, message);
			return;
		}

		String value = formatVol(estimate.getValue());
		String full = caption + ": " + value;
		setWrappingText(label, caption + "<br>" + value, full);
		label.setToolTipText(VOL_TOOLTIP + " " + full);
	}

	private void showRanges(double spot, double sigma)
	{
		double[] range7 = ExpectedRange.range90(spot, sigma, 7.0 / DAYS_PER_YEAR);
		double[] range30 = ExpectedRange.range90(spot, sigma, 30.0 / DAYS_PER_YEAR);

		String value7 = GpFormat.compact(range7[0]) + " – " + GpFormat.compact(range7[1]) + " gp";
		String value30 = GpFormat.compact(range30[0]) + " – " + GpFormat.compact(range30[1]) + " gp";

		setWrappingText(detailRange7Caption, "7-day range (90%)", "7-day range (90%): " + value7);
		setWrappingText(detailRange7Value, value7, "7-day range (90%): " + value7);
		setWrappingText(detailRange30Caption, "30-day range (90%)", "30-day range (90%): " + value30);
		setWrappingText(detailRange30Value, value30, "30-day range (90%): " + value30);

		detailRange7Caption.setVisible(true);
		detailRange7Value.setVisible(true);
		detailRange30Caption.setVisible(true);
		detailRange30Value.setVisible(true);
		targetPanel.setVisible(true);
		updateTargetProbability();
		detailPanel.revalidate();
		detailPanel.repaint();
	}

	private void clearRanges()
	{
		setWrappingText(detailRange7Caption, "", null);
		setWrappingText(detailRange7Value, "", null);
		setWrappingText(detailRange30Caption, "", null);
		setWrappingText(detailRange30Value, "", null);
		detailRange7Caption.setVisible(false);
		detailRange7Value.setVisible(false);
		detailRange30Caption.setVisible(false);
		detailRange30Value.setVisible(false);
		targetPanel.setVisible(false);
		targetField.setText("");
		setWrappingText(targetProbLabel, "", null);
		selectedSigma30 = Double.NaN;
	}

	private void updateTargetProbability()
	{
		if (!targetPanel.isVisible() || selectedSpot <= 0 || Double.isNaN(selectedSigma30))
		{
			setWrappingText(targetProbLabel, "", null);
			return;
		}

		Double target = parseTarget(targetField.getText());
		if (target == null)
		{
			setWrappingText(targetProbLabel, "Enter a target price", MODEL_ESTIMATE_TOOLTIP);
			return;
		}

		double prob = ExpectedRange.probabilityAbove(
			selectedSpot, target, selectedSigma30, 7.0 / DAYS_PER_YEAR);
		if (Double.isNaN(prob))
		{
			setWrappingText(targetProbLabel, "Probability unavailable", MODEL_ESTIMATE_TOOLTIP);
			return;
		}

		String text = String.format(
			"P(price > %s in 7 days) = %.1f%%",
			GpFormat.compact(target),
			prob * 100.0);
		setWrappingText(targetProbLabel, text, MODEL_ESTIMATE_TOOLTIP);
		// Ensure tooltip sticks even if HTML text updates clear it on some L&Fs.
		targetProbLabel.setToolTipText(MODEL_ESTIMATE_TOOLTIP);
	}

	private static void setWrappingText(JLabel label, String htmlBody, String tooltip)
	{
		if (htmlBody == null || htmlBody.isEmpty())
		{
			label.setText("");
			label.setToolTipText(null);
			return;
		}

		label.setText("<html>" + htmlBody + "</html>");
		label.setToolTipText(tooltip);
	}

	private static Double parseTarget(String text)
	{
		if (text == null)
		{
			return null;
		}
		String cleaned = text.trim().replace(",", "").replace("_", "");
		if (cleaned.isEmpty())
		{
			return null;
		}
		try
		{
			double value = Double.parseDouble(cleaned);
			return value > 0 ? value : null;
		}
		catch (NumberFormatException e)
		{
			return null;
		}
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
		setWrappingText(detailVol30Label, "", null);
		setWrappingText(detailVol1yLabel, "", null);
		detailVol1yLabel.setVisible(false);
		clearRanges();
		selectedSpot = 0;
	}

	void shutdown()
	{
		historyRequestId++;
		priceHistoryClient.cancelInFlight();
	}
}
