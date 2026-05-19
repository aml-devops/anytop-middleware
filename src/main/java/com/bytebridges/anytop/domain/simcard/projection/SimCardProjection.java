package com.bytebridges.anytop.domain.simcard.projection;

public interface SimCardProjection {

	Long getId();
	
	String getOperator();

	String getSimName();

	Boolean getIsActive();

	Integer getBalance();

}
