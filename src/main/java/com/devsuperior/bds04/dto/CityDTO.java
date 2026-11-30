package com.devsuperior.bds04.dto;

import java.io.Serializable;

import com.devsuperior.bds04.entities.City;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class CityDTO implements Serializable {
	private static final long serialVersionUID = 1L;
	
	private Long id;

	@Size(min = 3, max = 80, message = "Nome precisa ter de 3 a 80 caracteres.")
	@NotBlank(message = "Campo requerido")
	private String name;
	
	public CityDTO() {
	}

	public CityDTO(Long id, String name) {
		this.id = id;
		this.name = name;
	}
	
	public CityDTO(City entity) {
		id = entity.getId();
		name = entity.getName();
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}
}
