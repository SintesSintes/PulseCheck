import { FormControl, FormGroup } from '@angular/forms';
import { httpUrlValidator, timingsCrossValidator } from './monitor.validators';

describe('monitor.validators', () => {
  describe('httpUrlValidator', () => {
    const validator = httpUrlValidator();

    it('accepts valid http and https URLs', () => {
      expect(validator(new FormControl('https://api.pulsecheck.dev/health'))).toBeNull();
      expect(validator(new FormControl('http://localhost:8080/api/health'))).toBeNull();
    });

    it('rejects non-http protocols and malformed URLs', () => {
      expect(validator(new FormControl('ftp://files.example.com'))).toEqual({
        invalidUrlProtocol: true,
      });
      expect(validator(new FormControl('not-a-url'))).toEqual({
        invalidUrl: true,
      });
    });
  });

  describe('timingsCrossValidator', () => {
    const groupValidator = timingsCrossValidator('intervalSeconds', 'timeoutMs');

    it('passes when timeoutMs is strictly less than intervalSeconds * 1000', () => {
      const group = new FormGroup(
        {
          intervalSeconds: new FormControl(10),
          timeoutMs: new FormControl(9000),
        },
        { validators: groupValidator },
      );

      expect(group.errors).toBeNull();
    });

    it('fails when timeoutMs equals or exceeds intervalSeconds * 1000', () => {
      const group = new FormGroup(
        {
          intervalSeconds: new FormControl(10),
          timeoutMs: new FormControl(10000),
        },
        { validators: groupValidator },
      );

      expect(group.errors).toEqual({ timeoutExceedsInterval: true });
    });
  });
});
