/**
 * Environment configuration for the Amazon MVP Angular application.
 */
export interface EnvironmentConfig {
  readonly production: boolean;
  readonly apiBaseUrl: string;
}

/**
 * Default development environment settings.
 */
export const environment: EnvironmentConfig = {
  production: false,
  apiBaseUrl: '/api/v1'
};
