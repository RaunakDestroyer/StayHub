package com.example.Rating.Exception;

public class DuplicateResourceException extends RuntimeException
{
	public DuplicateResourceException(String message)
    {
        super(message);
    }
}
