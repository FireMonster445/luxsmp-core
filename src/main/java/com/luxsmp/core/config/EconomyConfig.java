package com.luxsmp.core.config;

import java.util.ArrayList;
import java.util.List;

public final class EconomyConfig {
	/** Only "economycraft" is implemented; kept explicit so operators can see the bridge in use. */
	public String provider = "economycraft";
	/** Record every purchase in the transaction log. */
	public boolean logTransactions = true;
	/** Refund a withdrawal if granting the purchase fails. */
	public boolean refundOnGrantFailure = true;

	public List<String> validate() {
		List<String> problems = new ArrayList<>();
		if (this.provider == null || this.provider.isBlank()) {
			problems.add("economy.provider must not be empty");
		}
		return problems;
	}
}
